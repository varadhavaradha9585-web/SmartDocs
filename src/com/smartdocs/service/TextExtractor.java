package com.smartdocs.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Converts supported formats to plain text using only the JDK (.docx is a zip of XML). */
public class TextExtractor {
    public static final Set<String> FORMATS = Set.of("txt", "md", "csv", "json", "log", "html", "htm", "xml", "docx");

    public String extract(String name, byte[] data) throws IOException {
        switch (ext(name)) {
            case "docx":
                try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(data))) {
                    for (ZipEntry e; (e = z.getNextEntry()) != null; )
                        if (e.getName().equals("word/document.xml"))
                            return new String(z.readAllBytes(), StandardCharsets.UTF_8).replace("</w:p>", "\n").replaceAll("<[^>]+>", "")
                                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"");
                }
                return "";
            case "html": case "htm": case "xml":
                return new String(data, StandardCharsets.UTF_8).replaceAll("(?s)<(script|style).*?</\\1>", " ").replaceAll("<[^>]+>", " ");
            default:
                return new String(data, StandardCharsets.UTF_8);
        }
    }

    public static String ext(String n) { int i = n.lastIndexOf('.'); return i < 0 ? "" : n.substring(i + 1).toLowerCase(); }
}
