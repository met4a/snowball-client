package dev.snowballclient.scenebench;

//? if >=26.2 {
import com.mojang.blaze3d.systems.GpuQueryPool;
import com.mojang.blaze3d.systems.RenderSystem;
//?} else {
/*import com.mojang.blaze3d.systems.TimerQuery;
*///?}

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
//? if >=26.2
import java.util.OptionalLong;

/**
 * Times every frame into arrays allocated up front, so recording costs a few nanoTime calls and no
 * garbage. Render thread only.
 *
 * <p>Per frame: the whole frame from one runTick to the next; the CPU's share (runTick start to the
 * command submit, without waiting for a swapchain image); the time spent waiting on the GPU or the
 * display (image acquire, submit and present); the GPU's own time between two timestamps in the
 * command stream (on 1.21.11, which has no timestamps, from its elapsed-time query); and the bytes the
 * render thread allocated.
 */
public final class FrameRecorder {
	private static final int CAPACITY = 1_200_000;
	/** Frames a GPU timestamp pair may take to come back before its slot is used again. */
	private static final int QUERY_SLOTS = 64;
	private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	private static final int[] FRAME = new int[CAPACITY];
	private static final int[] CPU = new int[CAPACITY];
	private static final int[] WAIT = new int[CAPACITY];
	private static final int[] GPU = new int[CAPACITY];
	private static final int[] ALLOC = new int[CAPACITY];

	//? if >=26.2 {
	private static GpuQueryPool pool;
	private static float timestampPeriod;
	//?} else {
	/*private static final TimerQuery.FrameProfile[] PROFILES = new TimerQuery.FrameProfile[QUERY_SLOTS];
	*///?}
	private static final int[] SLOT_FRAME = new int[QUERY_SLOTS];
	private static int slot;
	private static boolean slotOpen;

	/** Set while the menu is measured without its frame cap. */
	public static boolean menuUncapped;
	private static boolean recording;
	private static int count;
	private static long startNanos;
	private static long lastEnd;
	private static long frameStart;
	private static long submitStart;
	private static long presentEnd;
	private static long acquireWait;
	private static long allocAtStart;
	private static Runnable onFrameEnd = () -> {
	};

	private FrameRecorder() {
	}

	/** Runs after every frame, recorded or not. */
	static void onFrameEnd(Runnable listener) {
		onFrameEnd = listener;
	}

	static void start() {
		//? if >=26.2 {
		if (pool == null) {
			pool = RenderSystem.getDevice().createTimestampQueryPool(QUERY_SLOTS * 2);
			timestampPeriod = RenderSystem.getDevice().getDeviceInfo().timestampPeriod();
		}
		//?}
		java.util.Arrays.fill(SLOT_FRAME, -1);
		java.util.Arrays.fill(GPU, -1);
		slot = 0;
		slotOpen = false;
		count = 0;
		startNanos = System.nanoTime();
		lastEnd = startNanos;
		recording = true;
	}

	static void stop() {
		recording = false;
		slotOpen = false;
	}

	static int frames() {
		return count;
	}

	static double seconds() {
		return (lastEnd - startNanos) / 1e9;
	}

	public static void frameStart() {
		if (!recording) return;
		frameStart = System.nanoTime();
		submitStart = 0;
		presentEnd = 0;
		acquireWait = 0;
		allocAtStart = THREADS.getCurrentThreadAllocatedBytes();
	}

	public static void renderStart() {
		if (!recording || count >= CAPACITY) return;
		collect(slot);
		// A slot whose result never came back is dropped: its frame keeps -1 rather than a wrong time.
		SLOT_FRAME[slot] = count;
		//? if >=26.2 {
		RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, slot * 2);
		//?} else {
		/*TimerQuery.getInstance().beginProfile();
		*///?}
		slotOpen = true;
	}

	public static void waited(long nanos) {
		acquireWait += nanos;
	}

	public static void beforeSubmit() {
		if (!recording) return;
		if (slotOpen) {
			//? if >=26.2 {
			RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, slot * 2 + 1);
			//?} else {
			/*PROFILES[slot] = TimerQuery.getInstance().endProfile();
			*///?}
			slotOpen = false;
			slot = (slot + 1) % QUERY_SLOTS;
		}
		submitStart = System.nanoTime();
	}

	public static void afterPresent() {
		if (recording) presentEnd = System.nanoTime();
	}

	public static void frameEnd() {
		if (recording && count < CAPACITY && submitStart != 0 && presentEnd != 0) {
			long now = System.nanoTime();
			FRAME[count] = clamp(now - lastEnd);
			CPU[count] = clamp(submitStart - frameStart - acquireWait);
			WAIT[count] = clamp(presentEnd - submitStart + acquireWait);
			ALLOC[count] = clamp(THREADS.getCurrentThreadAllocatedBytes() - allocAtStart);
			lastEnd = now;
			count++;
		}
		onFrameEnd.run();
	}

	private static void collect(int index) {
		int frame = SLOT_FRAME[index];
		if (frame < 0) return;
		SLOT_FRAME[index] = -1;
		//? if >=26.2 {
		OptionalLong[] values = pool.getValues(index * 2, 2);
		if (values[0].isEmpty() || values[1].isEmpty()) return;
		long ticks = values[1].getAsLong() - values[0].getAsLong();
		if (ticks >= 0) GPU[frame] = clamp((long) (ticks * (double) timestampPeriod));
		//?} else {
		/*TimerQuery.FrameProfile profile = PROFILES[index];
		if (profile == null) return;
		PROFILES[index] = null;
		if (profile.isDone()) GPU[frame] = clamp(profile.get());
		else profile.cancel();
		*///?}
	}

	/** Fetches the timestamps still in flight; call a few frames after {@link #stop}. */
	static void drain() {
		for (int i = 0; i < QUERY_SLOTS; i++) collect(i);
	}

	/** Microseconds keep the saved files small and are far finer than the differences being measured. */
	private static int micros(int nanos) {
		return (nanos + 500) / 1000;
	}

	private static int clamp(long v) {
		return (int) Math.max(0, Math.min(Integer.MAX_VALUE, v));
	}

	static void write(Path file) throws IOException {
		Files.createDirectories(file.getParent());
		try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			out.write("frame_us,cpu_us,wait_us,gpu_us,alloc_bytes\n");
			StringBuilder line = new StringBuilder(96);
			for (int i = 0; i < count; i++) {
				line.setLength(0);
				line.append(micros(FRAME[i])).append(',').append(micros(CPU[i])).append(',').append(micros(WAIT[i])).append(',')
						.append(GPU[i] < 0 ? -1 : micros(GPU[i])).append(',').append(ALLOC[i]).append('\n');
				out.append(line);
			}
		}
	}
}
