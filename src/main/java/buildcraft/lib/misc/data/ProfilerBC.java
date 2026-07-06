package buildcraft.lib.misc.data;

import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * An extension for minecraft's {@link ProfilerFiller} class that returns {@link AutoCloseable} profiler sections.
 *
 * <b>Porting note:</b> {@code ProfilerFiller#startSection`/`endSection} no longer exist (renamed to
 * {@code push`/`pop}), and {@code Minecraft#mcProfiler} no longer exists -- the active profiler is now obtained via
 * the static {@link Profiler#get()}, which works on both client and server threads.
 */
public class ProfilerBC {

    public static ProfilerBC getClient() {
        return new ProfilerBC(Profiler.get());
    }

    private final ProfilerFiller profiler;

    public ProfilerBC(ProfilerFiller profiler) {
        this.profiler = profiler;
    }

    public IProfilerSection start(String name) {
        profiler.push(name);
        return profiler::pop;
    }

    public IProfilerSection start(String... names) {
        for (String s : names) {
            profiler.push(s);
        }
        return () -> {
            for (int i = 0; i < names.length; i++) {
                profiler.pop();
            }
        };
    }

    public interface IProfilerSection extends AutoCloseable {
        /** Ends the current profiler section. Will only throw if this was called incorrectly. */
        @Override
        void close();
    }
}
