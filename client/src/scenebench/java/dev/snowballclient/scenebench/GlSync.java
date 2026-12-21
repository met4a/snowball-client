package dev.snowballclient.scenebench;

import org.lwjgl.opengl.GL11;

/**
 * How long the render thread waits for the OpenGL driver to answer a question. A driver that runs OpenGL on
 * a thread of its own (NVIDIA's "threaded optimization") must finish the work queued before the question,
 * which makes every query slow and immediate-mode drawing cheap; one that does not answers at once. The
 * driver can choose differently from one launch to the next, so every run records it. Render thread only.
 */
final class GlSync {
	private static final int WARM_UP = 50;
	private static final int ROUNDS = 1000;

	private GlSync() {
	}

	/** Mean nanoseconds for one state call followed by one query. OpenGL only. */
	static long nanosPerQuery() {
		int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		for (int i = 0; i < WARM_UP; i++) ask(depthFunc);
		long start = System.nanoTime();
		for (int i = 0; i < ROUNDS; i++) ask(depthFunc);
		return (System.nanoTime() - start) / ROUNDS;
	}

	/** Sets what is already set, so nothing changes, but a threaded driver has to work through it first. */
	private static void ask(int depthFunc) {
		GL11.glDepthFunc(depthFunc);
		GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
	}
}
