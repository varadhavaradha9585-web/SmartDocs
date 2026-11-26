package com.smartdocs.util;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Deployment settings read from environment variables (with local defaults). */
public final class Config {
    private Config() {}
    public static final int PORT = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
    public static final Path DATA = Paths.get(System.getenv().getOrDefault("DATA_DIR", "data"));
    public static final String ADMIN_PASSWORD = System.getenv().getOrDefault("ADMIN_PASSWORD", "admin123");
}
