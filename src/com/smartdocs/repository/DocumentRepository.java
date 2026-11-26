package com.smartdocs.repository;

import com.smartdocs.model.Document;
import com.smartdocs.util.Config;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Documents kept in memory; originals in data/files/<id>, metadata in data/meta.tsv. */
public class DocumentRepository {
    private final Map<Long, Document> docs = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(1);
    private final Path dir = Config.DATA.resolve("files"), meta = Config.DATA.resolve("meta.tsv");

    public DocumentRepository() throws IOException { Files.createDirectories(dir); load(); }

    public Document create(String name, String format, String cat, String owner, byte[] data) {
        Document d = new Document();
        d.id = seq.getAndIncrement(); d.name = name.replace("\t", " "); d.format = format; d.owner = owner; d.size = data.length;
        d.category = cat; d.autoCategory = cat.equals("Auto"); d.uploadedAt = System.currentTimeMillis();
        try { Files.write(dir.resolve("" + d.id), data); } catch (IOException e) { throw new UncheckedIOException(e); }
        docs.put(d.id, d); persist();
        return d;
    }
    public Collection<Document> all() { return docs.values(); }
    public Optional<Document> find(long id) { return Optional.ofNullable(docs.get(id)); }
    public long count() { return docs.size(); }
    public byte[] bytes(Document d) throws IOException { return Files.readAllBytes(dir.resolve("" + d.id)); }
    public void delete(Document d) { docs.remove(d.id); try { Files.deleteIfExists(dir.resolve("" + d.id)); } catch (IOException ignored) {} persist(); }

    public synchronized void persist() {
        try {
            Files.write(meta, docs.values().stream().map(d -> String.join("\t", "" + d.id, d.name, d.format, d.category, "" + d.autoCategory, "" + d.favorite, d.owner, "" + d.uploadedAt, "" + d.size)).toList());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void load() throws IOException {
        if (!Files.exists(meta)) return;
        for (String l : Files.readAllLines(meta)) {
            String[] p = l.split("\t"); if (p.length < 9 || !Files.exists(dir.resolve(p[0]))) continue;
            Document d = new Document();
            d.id = Long.parseLong(p[0]); d.name = p[1]; d.format = p[2]; d.category = p[3]; d.autoCategory = Boolean.parseBoolean(p[4]);
            d.favorite = Boolean.parseBoolean(p[5]); d.owner = p[6]; d.uploadedAt = Long.parseLong(p[7]); d.size = Long.parseLong(p[8]);
            docs.put(d.id, d); seq.set(Math.max(seq.get(), d.id + 1));
        }
    }
}
