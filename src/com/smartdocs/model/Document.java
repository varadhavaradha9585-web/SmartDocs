package com.smartdocs.model;

public class Document {
    public long id, size, uploadedAt;
    public String name, format, category, owner, keywords = "", text = "";
    public volatile String status = "PROCESSING";
    public boolean autoCategory, favorite;
    public int words;
}
