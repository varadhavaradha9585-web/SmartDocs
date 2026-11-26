package com.smartdocs.web;

import com.smartdocs.model.Document;
import com.smartdocs.service.*;
import com.smartdocs.util.HttpError;
import com.smartdocs.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** REST API: auth + documents. Sessions use an HttpOnly cookie. */
public class ApiHandler implements HttpHandler {
    private final AuthService auth; private final DocumentService svc; private final ProcessingService proc;
    public ApiHandler(AuthService auth, DocumentService svc, ProcessingService proc) { this.auth = auth; this.svc = svc; this.proc = proc; }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try { route(ex); }
        catch (HttpError e) { json(ex, e.code, Map.of("error", e.getMessage())); }
        catch (Exception e) { e.printStackTrace(); json(ex, 500, Map.of("error", "Server error")); }
    }

    private void route(HttpExchange ex) throws Exception {
        String path = ex.getRequestURI().getPath().substring(4), m = ex.getRequestMethod();
        Map<String, String> q = query(ex.getRequestURI().getRawQuery());
        String token = cookie(ex, "sid");

        // ---- public endpoints ----
        switch (path) {
            case "/login": case "/register": {
                String b = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String name = Json.field(b, "username").trim(), pw = Json.field(b, "password");
                String t = path.equals("/login") ? auth.login(name, pw) : auth.register(name, pw);
                ex.getResponseHeaders().add("Set-Cookie", "sid=" + t + "; Path=/; HttpOnly; SameSite=Lax");
                String[] s = auth.session(t);
                json(ex, 200, Map.of("username", s[0], "role", s[1])); return;
            }
            case "/me": {
                String[] s = auth.session(token);
                if (s == null) json(ex, 401, Map.of("error", "Please sign in")); else json(ex, 200, Map.of("username", s[0], "role", s[1]));
                return;
            }
            case "/logout":
                auth.logout(token); ex.getResponseHeaders().add("Set-Cookie", "sid=; Path=/; Max-Age=0");
                json(ex, 200, Map.of("ok", true)); return;
        }

        // ---- protected endpoints ----
        String[] s = auth.session(token);
        if (s == null) throw new HttpError(401, "Please sign in");
        String u = s[0]; boolean admin = s[1].equals("ADMIN");

        if (path.equals("/docs")) {
            if (m.equals("GET")) {
                String qs = q.getOrDefault("q", "");
                if (q.containsKey("log") && !qs.isBlank()) svc.log(u, "SEARCH", qs);
                json(ex, 200, svc.list(qs, q.getOrDefault("cat", ""), "true".equals(q.get("fav")), u, admin)); return;
            }
            if (m.equals("POST")) { // raw file bytes in body, name & category in query
                String name = q.getOrDefault("name", "file");
                boolean ok = svc.upload(name, q.getOrDefault("category", "Auto"), ex.getRequestBody().readAllBytes(), u);
                json(ex, 200, Map.of("rejected", ok ? List.of() : List.of(name))); return;
            }
        } else if (path.startsWith("/docs/")) {
            String[] p = path.substring(6).split("/");
            long id = Long.parseLong(p[0]);
            if (p.length == 2 && p[1].equals("download")) {
                Document d = svc.get(id, u, admin); svc.log(u, "DOWNLOAD", d.name);
                byte[] b = svc.bytes(d);
                ex.getResponseHeaders().set("Content-Type", "application/octet-stream");
                ex.getResponseHeaders().set("Content-Disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode(d.name, StandardCharsets.UTF_8).replace("+", "%20"));
                ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); return;
            }
            switch (m) {
                case "GET": json(ex, 200, svc.detail(id, u, admin)); return;
                case "PATCH": svc.update(id, q.get("category"), q.containsKey("favorite") ? Boolean.valueOf(q.get("favorite")) : null, u, admin); json(ex, 200, Map.of("ok", true)); return;
                case "DELETE": svc.delete(id, u, admin); json(ex, 200, Map.of("ok", true)); return;
            }
        } else if (path.equals("/stats")) { json(ex, 200, svc.stats(u, admin)); return; }
        else if (path.equals("/activity")) { json(ex, 200, svc.activity(u, admin)); return; }
        else if (path.equals("/reindex") && m.equals("POST")) {
            if (!admin) throw new HttpError(403, "Admins only");
            proc.reindexAll(); json(ex, 200, Map.of("ok", true)); return;
        }
        throw new HttpError(404, "Not found");
    }

    private static String cookie(HttpExchange ex, String name) {
        String h = ex.getRequestHeaders().getFirst("Cookie");
        if (h == null) return null;
        for (String c : h.split(";\\s*")) if (c.startsWith(name + "=")) return c.substring(name.length() + 1);
        return null;
    }
    private static Map<String, String> query(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null) return m;
        for (String p : raw.split("&")) { String[] kv = p.split("=", 2); m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : ""); }
        return m;
    }
    private static void json(HttpExchange ex, int code, Object o) throws IOException {
        byte[] b = Json.of(o).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, b.length); ex.getResponseBody().write(b); ex.close();
    }
}
