package com.smartdocs.service;

import com.smartdocs.repository.UserRepository;
import com.smartdocs.util.Hashing;
import com.smartdocs.util.HttpError;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuthService {
    private final UserRepository users;
    private final Map<String, String[]> sessions = new ConcurrentHashMap<>(); // token -> [user, role]
    public AuthService(UserRepository users) { this.users = users; }

    public String register(String u, String p) {
        if (!u.matches("[A-Za-z0-9_]{3,20}")) throw new HttpError(400, "Username must be 3-20 letters, numbers or _");
        if (p.length() < 6) throw new HttpError(400, "Password must be at least 6 characters");
        if (users.find(u).isPresent()) throw new HttpError(400, "Username already taken");
        users.save(u, Hashing.hash(p), "USER");
        return login(u, p);
    }
    public String login(String u, String p) {
        var rec = users.find(u);
        if (rec.isEmpty() || !Hashing.matches(p, rec.get()[0])) throw new HttpError(401, "Invalid username or password");
        String t = Hashing.token(); sessions.put(t, new String[]{u, rec.get()[1]});
        return t;
    }
    public String[] session(String token) { return token == null ? null : sessions.get(token); }
    public void logout(String token) { if (token != null) sessions.remove(token); }
}
