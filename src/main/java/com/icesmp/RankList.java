package com.icesmp;

import java.util.ArrayList;
import java.util.List;

final class RankList {
    record R(String key, String title) {}
    static List<R> all() {
        List<R> l = new ArrayList<>();
        for (ICEsmp.Rank r : ICEsmp.RANKS.values()) l.add(new R(r.key(), r.title()));
        return l;
    }
}
