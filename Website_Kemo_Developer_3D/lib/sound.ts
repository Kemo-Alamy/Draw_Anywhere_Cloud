"use client";
// Synthesised sound FX (no audio files needed): glass shatter + whoosh.
let ctx: AudioContext | null = null;
let muted = false;
let unlocked = false;
const listeners = new Set<() => void>();

export function initSound() {
  try {
    muted = localStorage.getItem("kemo_muted") === "1";
  } catch {}
  const unlock = () => {
    unlocked = true;
    try {
      ctx ??= new (window.AudioContext || (window as any).webkitAudioContext)();
      ctx.resume();
    } catch {}
  };
  ["pointerdown", "keydown", "wheel", "touchstart"].forEach((e) =>
    window.addEventListener(e, unlock, { once: true, passive: true })
  );
}
export const isMuted = () => muted;
export function setMuted(v: boolean) {
  muted = v;
  try {
    localStorage.setItem("kemo_muted", v ? "1" : "0");
  } catch {}
  listeners.forEach((l) => l());
}
export const onSoundChange = (fn: () => void) => {
  listeners.add(fn);
  return () => { listeners.delete(fn); };
};

function noise(c: AudioContext, dur: number) {
  const buf = c.createBuffer(1, Math.floor(c.sampleRate * dur), c.sampleRate);
  const d = buf.getChannelData(0);
  for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
  const src = c.createBufferSource();
  src.buffer = buf;
  return src;
}

export function playGlass() {
  if (muted || !unlocked || !ctx) return;
  const c = ctx, t = c.currentTime;
  const n = noise(c, 0.6);
  const hp = c.createBiquadFilter();
  hp.type = "highpass";
  hp.frequency.value = 3500;
  const g = c.createGain();
  g.gain.setValueAtTime(0.5, t);
  g.gain.exponentialRampToValueAtTime(0.001, t + 0.55);
  n.connect(hp).connect(g).connect(c.destination);
  n.start(t);
  for (let i = 0; i < 9; i++) {
    const o = c.createOscillator(), og = c.createGain();
    o.type = "triangle";
    o.frequency.value = 2200 + Math.random() * 4800;
    const s = t + Math.random() * 0.25;
    og.gain.setValueAtTime(0.0001, s);
    og.gain.exponentialRampToValueAtTime(0.12, s + 0.005);
    og.gain.exponentialRampToValueAtTime(0.0001, s + 0.18);
    o.connect(og).connect(c.destination);
    o.start(s);
    o.stop(s + 0.2);
  }
}

export function playWhoosh() {
  if (muted || !unlocked || !ctx) return;
  const c = ctx, t = c.currentTime;
  const n = noise(c, 2);
  const bp = c.createBiquadFilter();
  bp.type = "bandpass";
  bp.Q.value = 0.8;
  bp.frequency.setValueAtTime(300, t);
  bp.frequency.exponentialRampToValueAtTime(5000, t + 1.4);
  const g = c.createGain();
  g.gain.setValueAtTime(0.0001, t);
  g.gain.exponentialRampToValueAtTime(0.5, t + 0.9);
  g.gain.exponentialRampToValueAtTime(0.0001, t + 1.9);
  n.connect(bp).connect(g).connect(c.destination);
  n.start(t);
}
