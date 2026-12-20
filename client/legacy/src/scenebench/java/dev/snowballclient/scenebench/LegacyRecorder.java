package dev.snowballclient.scenebench;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Minecraft 1.8.9's FrameRecorder: the same columns for the same moments of a frame. The GPU's time is
 * OpenGL's own elapsed-time query around everything the frame draws.
 */
public final class LegacyRecorder {
	private static final int CAPACITY = 1_200_000;
	/** Frames a GPU query may take to come back before its slot is used again. */
	private static final int QUERY_SLOTS = 64;
	private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	private static final int[] FRAME = new int[CAPACITY];
	private static final int[] CPU = new int[CAPACITY];
	private static final int[] WAIT = new int[CAPACITY];
	private static final int[] GPU = new int[CAPACITY];
	private static final int[] ALLOC = new int[CAPACITY];
	private static final int[] QUERIES = new int[QUERY_SLOTS];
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
	private static long allocAtStart;
	private static Runnable onFrameEnd = () -> {
	};

	private LegacyRecorder() {
	}

	/** Runs after every frame, recorded or not. */
	static void onFrameEnd(Runnable listener) {
		onFrameEnd = listener;
	}

	static void start() {
		if (QUERIES[0] == 0) {
			for (int i = 0; i < QUERY_SLOTS; i++) QUERIES[i] = GL15.glGenQueries();
		}
		Arrays.fill(SLOT_FRAME, -1);
		Arrays.fill(GPU, -1);
		slot = 0;
		slotOpen = false;
		count = 0;
		submitStart = 0;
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
		allocAtStart = THREADS.getCurrentThreadAllocatedBytes();
	}

	public static void renderStart() {
		if (!recording || count >= CAPACITY) return;
		collect(slot);
		SLOT_FRAME[slot] = count;
		GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, QUERIES[slot]);
		slotOpen = true;
	}

	public static void beforeSubmit() {
		if (!recording) return;
		if (slotOpen) {
			GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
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
			CPU[count] = clamp(submitStart - frameStart);
			WAIT[count] = clamp(presentEnd - submitStart);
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
		// A result that is not there after 64 frames is left out rather than waited for.
		if (GL15.glGetQueryObjecti(QUERIES[index], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
		GPU[frame] = clamp(GL33.glGetQueryObjecti64(QUERIES[index], GL15.GL_QUERY_RESULT));
	}

	/** Fetches the queries still in flight; call a few frames after {@link #stop}. */
	static void drain() {
		for (int i = 0; i < QUERY_SLOTS; i++) collect(i);
	}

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
			for (int i = 0; i < count; i++) {
				out.write(micros(FRAME[i]) + "," + micros(CPU[i]) + "," + micros(WAIT[i]) + "," + (GPU[i] < 0 ? -1 : micros(GPU[i])) + "," + ALLOC[i] + "\n");
			}
		}
	}
}
