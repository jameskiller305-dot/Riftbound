package com.riftbound.smp;

import java.util.*;

/** Lore book text. Each page is kept under ~250 characters (written-book page limit). */
public final class LoreBooks {
    public record BookDef(String id, String title, List<String> pages) {}
    private static final Map<String, BookDef> BOOKS = new LinkedHashMap<>();

    private static void add(String id, String title, String... pages) { BOOKS.put(id, new BookDef(id, title, List.of(pages))); }

    static {
        add("last_journal", "The Last Journal",
            "Day 3. The Council sent a scout into the old ruins. He has not returned. I have been told not to ask.",
            "Day 9. I found drawings of three altars. The Council has never mentioned them in any session.",
            "Day 14. They keep saying 'the Twelve' as if it were a prayer. No one will tell me who the Twelve were.",
            "Day 20. The scout came back. He is dead, yet he walks. His shadow moves on its own, a half-step apart from him.",
            "Day 21. My last clue: 'The first seal lies where stone weeps beneath the earth.' I go below at dawn.");
        add("three_seals", "The Three Seals",
            "Three altars stand in hidden places. Each holds a Core. Each Core is bound to a seal, and the seals share one system of containment.",
            "Void, Embers, Forgotten. The seals depend on one another. Break one carelessly and the others weaken.",
            "Three places. Three Cores. Three seals. One mistake can silence them all.");
        add("ashen_records", "The Ashen Records",
            "The Cores collect echoes of the dead. That is why they can pull a life back.",
            "Combined, they may restore life, or create something false. The Council knew, and chose to hide the consequences.",
            "At the Altar of Embers the ritual is a sequence. Ash first. Then the breath of the dead. Last, the ember that never went out.",
            "The second remembers the fire.");
        add("kings_confession", "The King's Confession",
            "I, Aurelian, tried to bring my brother back. Something returned. It was not quite my brother.",
            "I built the altars to hold what I had done. I entrusted the Twelve with weapons to guard them.",
            "I kept two things: a fragment of my crown, and the Broken Seal. Both remember what I did.");
        add("twelve_names", "The Twelve Names",
            "The Council erased the names of the guardians from every record. Only the weapons remember.",
            "THEY DID NOT ALL DIE.",
            "The names are bound to the Core of the Forgotten. The third waits where even names disappear.",
            "To wake the final puzzle: show the Sigil, read the names, then offer the Token of the keepers.");
        add("records_fallen", "The Records of the Fallen",
            "The scout is recorded as missing. Nothing more was written.",
            "An experiment subject was observed changing. The notes stop mid-sentence.",
            "A prisoner was forgotten below. No one signed for them.",
            "It is waiting for all of us.");
        add("last_truth", "The Last Truth",
            "The Cores are not tools of resurrection. They are components of a prison.",
            "Aurelian weakened the prison when he used them. The seals have been failing since.",
            "A hidden ritual can return the lost in great numbers. It needs all three altars, a vessel, and a sacrifice that can never be replaced.",
            "It may be done only so many times. Each time, the prison weakens further.");
        add("core_void_book", "Core of the Void",
            "The Core of the Void sleeps beneath the first altar and answers only to those who have read the Journal.",
            "It anchors the first seal. Without it, darkness leaks upward.");
        add("core_embers_book", "Core of Embers",
            "The Core of Embers was forged from the failed experiments. Its altar burns only when fed in order.",
            "It anchors the second seal and remembers every sacrifice.");
        add("core_forgotten_book", "Core of the Forgotten",
            "The Core of the Forgotten holds the erased names of the Twelve.",
            "It anchors the third seal. Its altar opens in stages, not all at once.");
    }

    public static Collection<BookDef> all() { return BOOKS.values(); }
    public static BookDef get(String id) { return BOOKS.get(id); }
    public static Set<String> ids() { return BOOKS.keySet(); }
}
