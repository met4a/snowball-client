import { describe, expect, it } from 'vitest';
import { LaunchTimer, readTitleLine } from '../src/core/process/LaunchTimer.js';

describe('launch timing', () => {
  it('times each step, side-by-side steps on their own, and the whole', async () => {
    let now = 1000;
    const timer = new LaunchTimer(() => now);
    let finishJava!: () => void;
    const java = timer.time('prepare.java', new Promise<void>((resolve) => (finishJava = resolve)));
    const files = timer.time('prepare.files', Promise.resolve('files'));
    now += 40;
    expect(await files).toBe('files');
    now += 60;
    finishJava();
    await java;
    expect(timer.measure('buildLaunchPlan', () => {
      now += 5;
      return 'plan';
    })).toBe('plan');
    await expect(timer.time('session', Promise.reject(new Error('signed out')))).rejects.toThrow('signed out');
    const summary = timer.summary();
    expect(summary.totalMs).toBe(105);
    expect(summary.steps.map((s) => s.step)).toEqual(['prepare.files', 'prepare.java', 'buildLaunchPlan', 'session']);
    expect(summary.steps.find((s) => s.step === 'prepare.java')?.ms).toBe(100);
    expect(summary.steps.find((s) => s.step === 'buildLaunchPlan')?.ms).toBe(5);
  });

  it("reads the client's line at its first title screen", () => {
    expect(readTitleLine('Title screen after 14250 ms (Snowball Client start-up 312 ms)')).toEqual({ jvmUptimeMs: 14250, snowballInitMs: 312 });
    expect(readTitleLine('Sound engine started')).toBeNull();
    expect(readTitleLine('[Chat] Title screen after 1 ms (Snowball Client start-up 1 ms)')).toBeNull();
  });
});
