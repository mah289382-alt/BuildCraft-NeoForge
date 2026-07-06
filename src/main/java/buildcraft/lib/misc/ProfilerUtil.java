package buildcraft.lib.misc;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.text.NumberFormat;
import java.util.List;

import net.minecraft.util.profiling.ProfileCollector;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.ResultField;

import buildcraft.api.core.BCLog;

/** Provides a few methods for writing the results from a vanilla {@link ProfilerFiller} to a file or something
 * else.
 *
 * <p>
 * <b>Porting note:</b> {@link ProfilerFiller} itself is a pure recording interface in modern versions (push/pop
 * only); querying the recorded results requires a {@link ProfileCollector}, which is what {@link
 * net.minecraft.util.profiling.ActiveProfiler} implements. Callers must construct a real {@code ActiveProfiler}
 * for any code path that wants to read results back out - {@code Profiler.get()} alone will not do, since it
 * just returns the thread-local active filler (typically the no-op {@code InactiveProfiler}). */
public class ProfilerUtil {

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} with {@link System#out} as the
     * {@link ILogAcceptor}. */
    public static void printProfilerResults(ProfileCollector profiler, String rootName) {
        printProfilerResults(profiler, rootName, -1);
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} with {@link System#out} as the
     * {@link ILogAcceptor}. */
    public static void printProfilerResults(ProfileCollector profiler, String rootName, long totalNanoseconds) {
        writeProfilerResults(profiler, rootName, totalNanoseconds, System.out::println);
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} with {@link BCLog#logger
     * BCLog.logger}::{@link org.apache.logging.log4j.Logger#info(CharSequence) info} as the {@link ILogAcceptor}. */
    public static void logProfilerResults(ProfileCollector profiler, String rootName) {
        logProfilerResults(profiler, rootName, -1);
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} with {@link BCLog#logger
     * BCLog.logger}::{@link org.apache.logging.log4j.Logger#info(CharSequence) info} as the {@link ILogAcceptor}. */
    public static void logProfilerResults(ProfileCollector profiler, String rootName, long totalNanoseconds) {
        writeProfilerResults(profiler, rootName, totalNanoseconds, BCLog.logger::info);
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} but saves the output to a file.
     *
     * @throws IOException if the destination directory could not be created, or the file exists but is a
     *             directory rather than a regular file, or cannot be opened for any other reason. Also thrown if
     *             an I/O exception occurred while writing the profiler results. */
    public static void saveProfilerResults(ProfileCollector profiler, String rootName, Path dest) throws IOException {
        saveProfilerResults(profiler, rootName, -1, dest);
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} but saves the output to a file.
     *
     * @throws IOException if the destination directory could not be created. Also thrown if the file exists but
     *             is a directory rather than a regular file, or cannot be opened for any other reason. Also
     *             thrown if an I/O exception occurred while writing the profiler results. */
    public static void saveProfilerResults(ProfileCollector profiler, String rootName, File dest) throws IOException {
        dest = dest.getAbsoluteFile();
        File parent = dest.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create the parent directory " + parent);
        }
        saveProfilerResults(profiler, rootName, -1, dest.toPath());
    }

    /** Calls {@link #writeProfilerResults(ProfileCollector, String, ILogAcceptor)} but saves the output to a file.
     *
     * @param totalNanoseconds The total amount of time that the profiler's root section took, or -1 if this isn't
     *            known.
     * @throws IOException if the file exists but is a directory rather than a regular file, or does not exist but
     *             cannot be created, or cannot be opened for any other reason. Also thrown if an I/O exception
     *             occurred while writing the profiler results. */
    public static void saveProfilerResults(ProfileCollector profiler, String rootName, long totalNanoseconds, Path dest)
        throws IOException {
        try (BufferedWriter br = Files.newBufferedWriter(dest, StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.CREATE)) {
            writeProfilerResults(profiler, rootName, totalNanoseconds, str -> {
                br.write(str);
                br.newLine();
            });
            br.flush();
        }
    }

    /** @param rootName The base name to use. Most of the time you just want to use "root".
     * @param dest The method to call with the finished lines.
     * @throws E if {@link ILogAcceptor#write(String)} throws an exception. */
    public static <E extends Throwable> void writeProfilerResults(ProfileCollector profiler, String rootName,
        ILogAcceptor<E> dest) throws E {
        writeProfilerResults(profiler, rootName, -1, dest);
    }

    /** @param rootName The base name to use. Most of the time you just want to use "root".
     * @param totalNanoseconds The total amount of time that the profiler's root section took, or -1 if this isn't
     *            known.
     * @param dest The method to call with the finished lines.
     * @throws E if {@link ILogAcceptor#write(String)} throws an exception. */
    public static <E extends Throwable> void writeProfilerResults(ProfileCollector profiler, String rootName,
        long totalNanoseconds, ILogAcceptor<E> dest) throws E {
        writeProfilerResults_Internal(profiler.getResults(), rootName, totalNanoseconds, 0, dest);
    }

    private static <E extends Throwable> void writeProfilerResults_Internal(ProfileResults results,
        String sectionName, long totalNanoseconds, int indent, ILogAcceptor<E> dest) throws E {

        List<ResultField> list = results.getTimes(sectionName);

        if (list.size() >= 3) {
            for (int i = 1; i < list.size(); ++i) {
                ResultField result = list.get(i);
                StringBuilder builder = new StringBuilder();
                builder.append(StringUtilBC.formatDirect("[%02d] ", indent));
                builder.append("|   ".repeat(indent));

                builder.append(result.name);
                builder.append(" - ");
                builder.append(StringUtilBC.formatDirect("%.2f", result.percentage));
                builder.append("%/");
                builder.append(StringUtilBC.formatDirect("%.2f", result.globalPercentage));
                if (totalNanoseconds > 0) {
                    builder.append(" (");
                    long nano = (long) (result.globalPercentage * totalNanoseconds / 100);
                    if (nano < 99_999) {
                        builder.append(NumberFormat.getInstance().format(nano));
                        builder.append("ns");
                    } else if (nano < 99_999_999) {
                        builder.append(NumberFormat.getInstance().format(nano / 1000));
                        builder.append("µs");
                    } else if (nano < 99_999_999_999L) {
                        builder.append(NumberFormat.getInstance().format(nano / 1_000_000));
                        builder.append("ms");
                    } else {
                        builder.append(NumberFormat.getInstance().format(nano / 1_000_000_000));
                        builder.append("s");
                    }
                    builder.append(")");
                }
                dest.write(builder.toString());

                if (!"unspecified".equals(result.name)) {
                    if (indent > 20) {
                        // Something probably went wrong
                        dest.write("[[ Too deep! ]]");
                        continue;
                    }
                    writeProfilerResults_Internal(results, sectionName + "." + result.name, totalNanoseconds,
                        indent + 1, dest);
                }
            }
        }
    }

    /** @param <E> The base exception type that {@link #write(String)} might throw. Used to allow writing to files to
     *            throw a (checked) exception, but {@link System#out} to never throw. */
    public interface ILogAcceptor<E extends Throwable> {
        void write(String line) throws E;
    }

    public interface ProfilerEntry {
        void startSection(String name);

        void endSection();

        default void endStartSection(String name) {
            endSection();
            startSection(name);
        }

        default void push(String name) { startSection(name); }
        default void pop() { endSection(); }
        default void popPush(String name) { endStartSection(name); }
    }

    public static ProfilerEntry createEntry(ProfilerFiller p1, ProfilerFiller p2) {
        if (p1 != null && p2 != null) {
            return new ProfilerEntry2(p1, p2);
        } else if (p1 != null) {
            return new ProfilerEntry1(p1);
        } else if (p2 != null) {
            return new ProfilerEntry1(p2);
        } else {
            return ProfilerEntry0.INSTANCE;
        }
    }

    enum ProfilerEntry0 implements ProfilerEntry {
        INSTANCE;

        @Override
        public void startSection(String name) {
            // NO-OP
        }

        @Override
        public void endSection() {
            // NO-OP
        }
    }

    private record ProfilerEntry1(ProfilerFiller p) implements ProfilerEntry {
        @Override
        public void startSection(String name) {
            p.push(name);
        }

        @Override
        public void endSection() {
            p.pop();
        }
    }

    private record ProfilerEntry2(ProfilerFiller p1, ProfilerFiller p2) implements ProfilerEntry {
        @Override
        public void startSection(String name) {
            p1.push(name);
            p2.push(name);
        }

        @Override
        public void endSection() {
            p1.pop();
            p2.pop();
        }
    }

}
