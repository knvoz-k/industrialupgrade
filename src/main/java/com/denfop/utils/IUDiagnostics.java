package com.denfop.utils;

import net.minecraft.block.properties.IProperty;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary diagnostics for the "machine turns into a purple missing-model block" investigation.
 * <p>
 * Every line is prefixed with {@code [IU-DIAG]} so it can be grepped out of latest.log. Logging can be
 * disabled with {@code -Diu.diag=false}. This class only observes; it never changes any state.
 */
public final class IUDiagnostics {

    public static final String PREFIX = "[IU-DIAG] ";
    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("iu.diag", "true"));
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    private static final int MAX_REPORTED = 4000;

    private IUDiagnostics() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    public static void log(String message) {
        if (enabled()) {
            System.out.println(PREFIX + message);
        }
    }

    /**
     * Logs a message only the first time the given key is seen. Used for events that repeat per position or
     * per block (chunk meshing calls these paths very often).
     */
    public static void logOnce(String key, String message) {
        if (!enabled() || REPORTED.size() > MAX_REPORTED) {
            return;
        }
        if (REPORTED.add(key)) {
            System.out.println(PREFIX + message);
        }
    }

    /**
     * True when the key was already logged (or logging is disabled / the report cap is reached). Lets callers skip
     * expensive detail collection before calling {@link #logOnce(String, String)}.
     */
    public static boolean alreadyReported(String key) {
        return !enabled() || REPORTED.size() > MAX_REPORTED || REPORTED.contains(key);
    }

    public static String thread() {
        return Thread.currentThread().getName();
    }

    /**
     * Short "Class.method:line" of the first caller outside this class, used to tell apart identical events fired
     * from different code paths (e.g. the Ponder preview world vs the real client world).
     */
    public static String caller() {
        return callerChain(1);
    }

    /**
     * Joins up to {@code frames} caller frames outside this class with '&lt;', outermost last. Longer chains make
     * it possible to tell the Ponder preview world apart from the real netty/client chunk path in log keys.
     */
    public static String callerChain(int frames) {
        final StackTraceElement[] elements = new Throwable().getStackTrace();
        final StringBuilder builder = new StringBuilder();
        int found = 0;
        for (StackTraceElement element : elements) {
            if (element.getClassName().equals(IUDiagnostics.class.getName())) {
                continue;
            }
            if (found > 0) {
                builder.append('<');
            }
            final String className = element.getClassName();
            final int dot = className.lastIndexOf('.');
            builder.append(dot < 0 ? className : className.substring(dot + 1))
                    .append('.')
                    .append(element.getMethodName())
                    .append(':')
                    .append(element.getLineNumber());
            if (++found >= Math.max(1, frames)) {
                break;
            }
        }
        return found == 0 ? "?" : builder.toString();
    }

    public static String side(IBlockAccess world) {
        if (world instanceof World) {
            return ((World) world).isRemote ? "CLIENT" : "SERVER";
        }
        return "BLOCKACCESS(" + (world == null ? "null" : world.getClass().getSimpleName()) + ")";
    }

    public static String side(World world) {
        return world == null ? "no-world" : (world.isRemote ? "CLIENT" : "SERVER");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static String props(Map<IProperty<?>, Comparable<?>> properties) {
        if (properties == null) {
            return "null";
        }
        StringBuilder builder = new StringBuilder("{");
        for (Map.Entry<IProperty<?>, Comparable<?>> entry : properties.entrySet()) {
            if (builder.length() > 1) {
                builder.append(", ");
            }
            IProperty property = entry.getKey();
            builder.append(property.getName());
            builder.append('=');
            try {
                builder.append(property.getName((Comparable) entry.getValue()));
            } catch (RuntimeException e) {
                builder.append(entry.getValue());
            }
        }
        return builder.append('}').toString();
    }

    public static String stack(Throwable throwable, int frames) {
        StringBuilder builder = new StringBuilder(String.valueOf(throwable));
        StackTraceElement[] elements = throwable.getStackTrace();
        int count = Math.min(frames, elements.length);
        for (int i = 0; i < count; i++) {
            builder.append("\n    at ").append(elements[i]);
        }
        return builder.toString();
    }

}
