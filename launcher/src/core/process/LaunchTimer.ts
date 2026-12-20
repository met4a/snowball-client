/**
 * How long each step of a launch took, from pressing Play to Minecraft's process starting. Steps
 * that run side by side (Java, mods and game files) are timed on their own, so their times can add
 * up to more than the whole. Written to the launcher's log after every launch; the benchmark reads
 * it from there (docs/perf).
 */
export class LaunchTimer {
  private readonly started: number;
  private readonly steps: Array<{ step: string; ms: number }> = [];

  constructor(private readonly now: () => number = () => performance.now()) {
    this.started = now();
  }

  /** Times work that is already under way, as one step. */
  async time<T>(step: string, work: Promise<T>): Promise<T> {
    const from = this.now();
    try {
      return await work;
    } finally {
      this.record(step, this.now() - from);
    }
  }

  /** Times work done right here, as one step. */
  measure<T>(step: string, work: () => T): T {
    const from = this.now();
    try {
      return work();
    } finally {
      this.record(step, this.now() - from);
    }
  }

  private record(step: string, ms: number): void {
    this.steps.push({ step, ms: Math.round(ms) });
  }

  /** Every step in the order it finished, and the time from the start to now. */
  summary(): { totalMs: number; steps: Array<{ step: string; ms: number }> } {
    return { totalMs: Math.round(this.now() - this.started), steps: [...this.steps] };
  }
}

/**
 * The client's line at its first title screen (see the client's SnowballClient): the JVM's uptime
 * then, and how long Snowball Client's own start-up took. Null for any other line.
 */
export function readTitleLine(message: string): { jvmUptimeMs: number; snowballInitMs: number } | null {
  const m = /^Title screen after (\d+) ms \(Snowball Client start-up (\d+) ms\)/.exec(message);
  return m ? { jvmUptimeMs: Number(m[1]), snowballInitMs: Number(m[2]) } : null;
}
