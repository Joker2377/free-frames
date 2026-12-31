package dev.freeframes.paths;

import java.util.Map;

record Layout(int stride, Map<String, Integer> offsets) {
    boolean has(String name) {
        return offsets.containsKey(name);
    }

    int at(int index, String name) {
        return index * stride + offsets.get(name);
    }
}
