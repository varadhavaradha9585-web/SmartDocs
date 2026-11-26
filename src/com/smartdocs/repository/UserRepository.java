package com.smartdocs.repository;

import com.smartdocs.util.Config;
import com.smartdocs.util.Hashing;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Users persisted in data/users.tsv  (username, passwordHash, role). */
public class UserRepository {
    private final Map<String, String[]> users = new ConcurrentHashMap<>();
    private final Path file = Config.DATA.resolve("users.tsv");

    public UserRepository() throws IOException {
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) for (String l : Files.readAllLines(file)) { String[] p = l.split("\t"); if (p.length == 3) users.put(p[0], new String[]{p[1], p[2]}); }
        if (!users.containsKey("admin")) save("admin", Hashing.hash(Config.ADMIN_PASSWORD), "ADMIN");
    }
    public Optional<String[]> find(String username) { return Optional.ofNullable(users.get(username)); }
    public synchronized void save(String username, String hash, String role) {
        users.put(username, new String[]{hash, role});
        try { Files.write(file, users.entrySet().stream().map(e -> e.getKey() + "\t" + e.getValue()[0] + "\t" + e.getValue()[1]).toList()); }
        catch (IOException e) { throw new RuntimeException(e); }
    }
}
