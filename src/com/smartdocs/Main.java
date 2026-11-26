package com.smartdocs;

import com.smartdocs.repository.*;
import com.smartdocs.service.*;
import com.smartdocs.util.Config;
import com.smartdocs.web.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** Entry point: wires the layers together and starts the HTTP server (JDK only, no libraries). */
public class Main {
    public static void main(String[] args) throws Exception {
        DocumentRepository docs = new DocumentRepository();
        UserRepository users = new UserRepository();
        IndexService index = new IndexService();
        ProcessingService proc = new ProcessingService(docs, new TextExtractor(), index);
        DocumentService svc = new DocumentService(docs, index, proc);
        AuthService auth = new AuthService(users);

        HttpServer server = HttpServer.create(new InetSocketAddress(Config.PORT), 0);
        server.createContext("/api", new ApiHandler(auth, svc, proc));
        server.createContext("/", new StaticHandler("public"));
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        proc.reindexAll(); // rebuild index in background from saved files
        System.out.println("SmartDocs running on port " + Config.PORT);
    }
}
