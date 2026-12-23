package com.denfop;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Localization {

    private static final char CAPTURE_START = '\u0001';
    private static final char CAPTURE_END = '\u0002';
    private static final ThreadLocal<List<Entry>> CAPTURE = new ThreadLocal<>();

    public Localization() {
    }


    public static String translate(String key) {
        final List<Entry> capture = CAPTURE.get();
        if (capture != null) {
            return captureEntry(capture, key, null);
        }
        return net.minecraft.util.text.translation.I18n.translateToLocal(key);
    }

    public static String translate(String key, Object... args) {
        final List<Entry> capture = CAPTURE.get();
        if (capture != null) {
            return captureEntry(capture, key, args);
        }
        return net.minecraft.util.text.translation.I18n.translateToLocalFormatted(key, args);
    }

    /**
     * Starts recording translation keys for the current thread instead of translating them.
     * Used by server side probe providers so that keys can be sent to the client and resolved
     * there in the player's own language.
     */
    public static void beginCapture() {
        CAPTURE.set(new ArrayList<>());
    }

    public static List<Entry> endCapture() {
        final List<Entry> entries = CAPTURE.get();
        CAPTURE.remove();
        return entries == null ? Collections.<Entry>emptyList() : entries;
    }

    private static String captureEntry(List<Entry> capture, String key, Object[] args) {
        capture.add(new Entry(key, args));
        return CAPTURE_START + Integer.toString(capture.size() - 1) + CAPTURE_END;
    }

    /**
     * Turns a string built while {@link #beginCapture()} was active into an {@link ITextComponent}
     * where captured translations become {@link TextComponentTranslation}s, so the client resolves them.
     */
    public static ITextComponent toComponent(String line, List<Entry> entries) {
        final List<ITextComponent> parts = new ArrayList<>();
        int pos = 0;
        while (pos < line.length()) {
            final int start = line.indexOf(CAPTURE_START, pos);
            if (start < 0) {
                parts.add(new TextComponentString(line.substring(pos)));
                break;
            }
            if (start > pos) {
                parts.add(new TextComponentString(line.substring(pos, start)));
            }
            final int end = line.indexOf(CAPTURE_END, start);
            if (end < 0) {
                parts.add(new TextComponentString(line.substring(start)));
                break;
            }
            try {
                final Entry entry = entries.get(Integer.parseInt(line.substring(start + 1, end)));
                parts.add(entry.args != null && entry.args.length > 0
                        ? new TextComponentTranslation(entry.key, entry.args)
                        : new TextComponentTranslation(entry.key));
            } catch (RuntimeException e) {
                parts.add(new TextComponentString(line.substring(start, end + 1)));
            }
            pos = end + 1;
        }
        if (parts.isEmpty()) {
            return new TextComponentString("");
        }
        final ITextComponent result = parts.get(0);
        for (int i = 1; i < parts.size(); i++) {
            result.appendSibling(parts.get(i));
        }
        return result;
    }

    public static final class Entry {
        public final String key;
        public final Object[] args;

        Entry(String key, Object[] args) {
            this.key = key;
            this.args = args;
        }
    }

}
