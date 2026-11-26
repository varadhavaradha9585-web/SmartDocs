package com.smartdocs.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.file.*;

/** Serves the frontend files from the public/ folder. */
public class StaticHandler implements HttpHandler {
    private final Path root;
    public StaticHandler(String dir) { root = Paths.get(dir).toAbsolutePath().normalize(); }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String p = ex.getRequestURI().getPath();
        Path f = root.resolve(p.equals("/") ? "index.html" : p.substring(1)).normalize();
        if (!f.startsWith(root) || !Files.isRegularFile(f)) { ex.sendResponseHeaders(404, -1); ex.close(); return; }
        String n = f.toString(), type = n.endsWith(".html") ? "text/html" : n.endsWith(".css") ? "text/css" : n.endsWith(".js") ? "text/javascript" : "application/octet-stream";
        byte[] b = Files.readAllBytes(f);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
    }
}
