package com.auralb.client.util;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chunk activity log.
 *
 * <p>Every block the server changes is fed in here from the level hook. A change is interesting for
 * one reason: the server only sends block updates for chunks it is ticking for a player, so a chunk
 * that changes while you are nowhere near it is a chunk someone else is standing in.</p>
 *
 * <p>Entries are kept per chunk with the newest timestamp and a hit count, and the log is bounded —
 * old chunks fall out once the map passes its cap — so a long session cannot grow without limit.</p>
 */
public final class ChunkActivity {

    private static final int MAX_CHUNKS = 4096;

    /** chunk key → {hitCount, lastSeenMillis}. Insertion ordered so the oldest can be dropped. */
    private static final Map<Long, long[]> LOG = new LinkedHashMap<>(256, 0.75f, false);
    private static final List<BlockPos> RECENT = new ArrayList<>();

    private ChunkActivity() {
    }

    public static void record(BlockPos pos) {
        long key = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
        long now = System.currentTimeMillis();
        long[] entry = LOG.get(key);
        if (entry == null) {
            if (LOG.size() >= MAX_CHUNKS) {
                Long oldest = LOG.keySet().iterator().next();
                LOG.remove(oldest);
            }
            LOG.put(key, new long[]{1L, now});
        } else {
            entry[0]++;
            entry[1] = now;
        }

        RECENT.add(pos.immutable());
        if (RECENT.size() > 64) {
            RECENT.remove(0);
        }
    }

    public static void clear() {
        LOG.clear();
        RECENT.clear();
    }

    /** All chunks with at least one recorded change, newest first. */
    public static List<Entry> entries() {
        List<Entry> list = new ArrayList<>(LOG.size());
        LOG.forEach((key, value) -> list.add(new Entry(unpackX(key), unpackZ(key), value[0], value[1])));
        list.sort((a, b) -> Long.compare(b.lastSeen(), a.lastSeen()));
        return list;
    }

    public static List<BlockPos> recent() {
        return RECENT;
    }

    public static long chunkKey(int x, int z) {
        return ((long) x & 0xFFFFFFFFL) | (((long) z & 0xFFFFFFFFL) << 32);
    }

    public static int unpackX(long key) {
        return (int) (key & 0xFFFFFFFFL);
    }

    public static int unpackZ(long key) {
        return (int) ((key >>> 32) & 0xFFFFFFFFL);
    }

    public record Entry(int chunkX, int chunkZ, long hits, long lastSeen) {
    }
}
