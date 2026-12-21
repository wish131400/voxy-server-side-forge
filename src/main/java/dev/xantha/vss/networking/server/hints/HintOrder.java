package dev.xantha.vss.networking.server.hints;

import java.util.LinkedHashMap;
import java.util.Map;

final class HintOrder {
    private HintOrder() {}

    static <K, V> Map.Entry<K, V> pollFirst(LinkedHashMap<K, V> map) {
        var it = map.entrySet().iterator();
        if (!it.hasNext()) return null;
        var entry = Map.Entry.copyOf(it.next());
        it.remove();
        return entry;
    }
}
