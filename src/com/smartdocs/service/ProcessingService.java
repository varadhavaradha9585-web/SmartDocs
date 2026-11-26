package com.smartdocs.service;

import com.smartdocs.model.Document;
import com.smartdocs.repository.DocumentRepository;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/** Background pipeline (worker thread pool): extract text -> keywords -> auto-category -> index. */
public class ProcessingService {
    static final Map<String, List<String>> CATS = new LinkedHashMap<>();
    static {
        CATS.put("Finance", List.of("invoice", "payment", "budget", "revenue", "tax", "profit", "bank", "expense", "salary"));
        CATS.put("Legal", List.of("contract", "agreement", "clause", "law", "party", "liability", "terms", "court"));
        CATS.put("Technical", List.of("code", "server", "api", "software", "data", "system", "database", "java", "error"));
        CATS.put("HR", List.of("employee", "hiring", "leave", "resume", "interview", "policy", "recruitment"));
    }
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final DocumentRepository repo; private final TextExtractor extractor; private final IndexService index;

    public ProcessingService(DocumentRepository repo, TextExtractor extractor, IndexService index) {
        this.repo = repo; this.extractor = extractor; this.index = index;
    }

    public void process(long id) { pool.submit(() -> run(id)); }

    public void reindexAll() { repo.all().forEach(d -> { d.status = "PROCESSING"; process(d.id); }); }

    private void run(long id) {
        Document d = repo.find(id).orElse(null);
        if (d == null) return;
        try {
            Thread.sleep(500); // simulates heavy parsing; remove if you like
            d.text = extractor.extract(d.name, repo.bytes(d));
            Map<String, Integer> tf = index.termFreq(d.text);
            d.words = IndexService.tokenize(d.text).size();
            d.keywords = tf.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(6).map(Map.Entry::getKey).collect(Collectors.joining(","));
            if (d.autoCategory) d.category = categorize(tf);
            index.index(id, tf);
            d.status = "INDEXED";
            repo.persist();
        } catch (Exception e) { d.status = "FAILED"; }
    }

    static String categorize(Map<String, Integer> tf) {
        String best = "General"; int max = 0;
        for (var e : CATS.entrySet()) {
            int s = e.getValue().stream().mapToInt(k -> tf.getOrDefault(k, 0)).sum();
            if (s > max) { max = s; best = e.getKey(); }
        }
        return best;
    }
}
