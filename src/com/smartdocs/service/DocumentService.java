package com.smartdocs.service;

import com.smartdocs.model.Document;
import com.smartdocs.repository.DocumentRepository;
import com.smartdocs.util.HttpError;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

public class DocumentService {
    private final DocumentRepository repo; private final IndexService index; private final ProcessingService proc;
    private final Deque<Map<String, Object>> activity = new ConcurrentLinkedDeque<>();

    public DocumentService(DocumentRepository repo, IndexService index, ProcessingService proc) { this.repo = repo; this.index = index; this.proc = proc; }

    // ---- activity log ----
    public void log(String user, String action, String detail) {
        activity.addFirst(Map.of("user", user, "action", action, "detail", detail, "time", System.currentTimeMillis()));
        while (activity.size() > 200) activity.pollLast();
    }
    public List<Map<String, Object>> activity(String u, boolean admin) {
        return activity.stream().filter(a -> admin || a.get("user").equals(u)).limit(12).collect(Collectors.toList());
    }

    // ---- access control ----
    private boolean visible(Document d, String u, boolean admin) { return admin || d.owner.equals(u); }
    public Document get(long id, String u, boolean admin) {
        Document d = repo.find(id).orElseThrow(() -> new HttpError(404, "Not found"));
        if (!visible(d, u, admin)) throw new HttpError(403, "Forbidden");
        return d;
    }
    public byte[] bytes(Document d) throws java.io.IOException { return repo.bytes(d); }

    // ---- commands ----
    public boolean upload(String name, String cat, byte[] data, String user) {
        String ext = TextExtractor.ext(name);
        if (!TextExtractor.FORMATS.contains(ext)) return false;
        Document d = repo.create(name, ext, cat.isBlank() ? "Auto" : cat, user, data);
        proc.process(d.id); log(user, "UPLOAD", name);
        return true;
    }
    public void update(long id, String cat, Boolean fav, String u, boolean admin) {
        Document d = get(id, u, admin);
        if (cat != null && !cat.isBlank()) { d.category = cat; d.autoCategory = false; log(u, "RECATEGORIZE", d.name + " → " + cat); }
        if (fav != null) d.favorite = fav;
        repo.persist();
    }
    public void delete(long id, String u, boolean admin) {
        Document d = get(id, u, admin);
        repo.delete(d); index.remove(id); log(u, "DELETE", d.name);
    }

    // ---- queries ----
    public List<Map<String, Object>> list(String q, String cat, boolean fav, String u, boolean admin) {
        List<String> terms = IndexService.tokenize(q).stream().filter(t -> !IndexService.STOP.contains(t)).collect(Collectors.toList());
        Map<Long, Double> scores = terms.isEmpty() ? null : index.search(terms, repo.count());
        Comparator<Document> cmp = scores == null
            ? Comparator.comparingLong((Document d) -> d.uploadedAt).reversed()
            : Comparator.comparingDouble((Document d) -> -scores.get(d.id));
        return repo.all().stream()
            .filter(d -> visible(d, u, admin)).filter(d -> cat.isEmpty() || cat.equals(d.category)).filter(d -> !fav || d.favorite)
            .filter(d -> scores == null || scores.containsKey(d.id)).sorted(cmp)
            .map(d -> summary(d, snippet(d, terms), scores == null ? 0 : scores.get(d.id))).collect(Collectors.toList());
    }

    public Map<String, Object> detail(long id, String u, boolean admin) {
        Document d = get(id, u, admin);
        Map<String, Object> m = summary(d, "", 0);
        m.put("text", d.text);
        Set<String> k = keys(d);
        m.put("similar", repo.all().stream().filter(o -> o.id != id && visible(o, u, admin))
            .map(o -> Map.entry(o, keys(o).stream().filter(k::contains).count())).filter(e -> e.getValue() > 0)
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(3)
            .map(e -> Map.<String, Object>of("id", e.getKey().id, "name", e.getKey().name)).collect(Collectors.toList()));
        return m;
    }

    public Map<String, Object> stats(String u, boolean admin) {
        List<Document> ds = repo.all().stream().filter(d -> visible(d, u, admin)).collect(Collectors.toList());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("docs", ds.size());
        m.put("words", ds.stream().mapToInt(d -> d.words).sum());
        m.put("terms", index.termCount());
        m.put("pending", ds.stream().filter(d -> d.status.equals("PROCESSING")).count());
        m.put("favorites", ds.stream().filter(d -> d.favorite).count());
        m.put("byCategory", ds.stream().collect(Collectors.groupingBy(d -> d.category, TreeMap::new, Collectors.counting())));
        return m;
    }

    // ---- helpers ----
    private Set<String> keys(Document d) { return d.keywords.isBlank() ? Set.of() : new HashSet<>(Arrays.asList(d.keywords.split(","))); }

    private Map<String, Object> summary(Document d, String snip, double score) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id); m.put("name", d.name); m.put("format", d.format); m.put("category", d.category); m.put("auto", d.autoCategory);
        m.put("status", d.status); m.put("owner", d.owner); m.put("size", d.size); m.put("words", d.words); m.put("favorite", d.favorite);
        m.put("time", d.uploadedAt); m.put("score", Math.round(score * 100) / 100.0); m.put("snippet", snip);
        m.put("keywords", d.keywords.isBlank() ? List.of() : Arrays.asList(d.keywords.split(",")));
        return m;
    }

    private String snippet(Document d, List<String> terms) {
        String c = d.text.replaceAll("\\s+", " "), lc = c.toLowerCase();
        int pos = -1;
        for (String t : terms) { pos = lc.indexOf(t); if (pos >= 0) break; }
        int s = Math.max(0, pos - 60);
        return (s > 0 ? "…" : "") + c.substring(s, Math.min(c.length(), s + 200));
    }
}
