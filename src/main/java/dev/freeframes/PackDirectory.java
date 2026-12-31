package dev.freeframes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class PackDirectory {
    private static final int MAX_ENTRIES = 65_536;
    private static final int MAX_NAME_CHARS = 4 * 1024 * 1024;
    private final ZipFile archive;
    private final Map<String, List<ZipEntry>> buckets;

    public PackDirectory(ZipFile archive, String prefix) {
        this.archive = archive;
        this.buckets = index(archive, prefix.isEmpty() ? "" : prefix + "/");
    }

    private static Map<String, List<ZipEntry>> index(ZipFile zip, String base) {
        if (zip.size() > MAX_ENTRIES) return null;
        var groups = new HashMap<String, List<ZipEntry>>();
        int remaining = MAX_NAME_CHARS;
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            String name = entry.getName();
            if (!name.startsWith(base) || entry.isDirectory()) continue;
            remaining -= name.length();
            if (remaining < 0) return null;
            int type = name.indexOf('/', base.length());
            int namespace = type < 0 ? -1 : name.indexOf('/', type + 1);
            int directory = namespace < 0 ? -1 : name.indexOf('/', namespace + 1);
            if (directory < 0) continue;
            String key = name.substring(base.length(), directory);
            groups.computeIfAbsent(key, unused -> new ArrayList<>()).add(entry);
        }
        return groups;
    }

    public boolean owns(ZipFile zip) {
        return archive == zip;
    }

    public Enumeration<? extends ZipEntry> lookup(String type, String namespace, String path) {
        if (buckets == null || path.isEmpty() || path.charAt(0) == '/' || namespace.indexOf('/') >= 0) return null;
        int slash = path.indexOf('/');
        String root = slash < 0 ? path : path.substring(0, slash);
        return Collections.enumeration(buckets.getOrDefault(type + "/" + namespace + "/" + root, List.of()));
    }
}
