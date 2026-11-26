package com.smartdocs.service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** In-memory inverted index with TF-IDF ranking and prefix matching. */
public class IndexService {
    public static final Set<String> STOP = Set.of("the","a","an","and","or","of","to","in","on","for","is","are","was","it","this","that","with","as","by","at","be","from","we","you","i","not","have","has");
    private final Map<String, Map<Long, Integer>> idx = new ConcurrentHashMap<>();

    public static List<String> tokenize(String s) {
        return s == null ? List.of() : Arrays.stream(s.toLowerCase().split("[^\\p{L}\\p{N}]+")).filter(x -> !x.isEmpty()).collect(Collectors.toList());
    }
    public Map<String, Integer> termFreq(String text) {
        Map<String, Integer> tf = new HashMap<>();
        for (String t : tokenize(text)) if (t.length() > 1 && !STOP.contains(t)) tf.merge(t, 1, Integer::sum);
        return tf;
    }
    public void index(long id, Map<String, Integer> tf) {
        remove(id);
        tf.forEach((t, c) -> idx.computeIfAbsent(t, k -> new ConcurrentHashMap<>()).put(id, c));
    }
    public void remove(long id) { idx.values().forEach(m -> m.remove(id)); }
    public int termCount() { return idx.size(); }

    public Map<Long, Double> search(List<String> terms, long totalDocs) {
        Map<Long, Double> score = new HashMap<>();
        for (String t : terms)
            for (var e : idx.entrySet()) {
                if (!e.getKey().startsWith(t) || e.getValue().isEmpty()) continue;
                double idf = Math.log(1 + (double) Math.max(totalDocs, 1) / e.getValue().size());
                double w = e.getKey().equals(t) ? 1.0 : 0.5;
                e.getValue().forEach((id, tf) -> score.merge(id, tf * idf * w, Double::sum));
            }
        return score;
    }
}
