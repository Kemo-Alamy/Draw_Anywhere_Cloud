"use client";
import { useEffect, useRef } from "react";

const VS = `
attribute vec2 a;
uniform float t, asp, dpr, ax;
uniform vec2 m;
varying float v;
varying float tw;
varying float ef;
float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
void main(){
  vec2 p = (a - .5) * vec2(7.2, 2.1);
  vec2 pw = vec2(p.x * .5, p.y);
  float w1 = sin(pw.x * 1.5 + pw.y * 1.1 - t * .32) * .5;
  float w2 = sin(pw.x * .7 - pw.y * 1.7 + t * .24) * .35;
  float band = (pw.y + .42 * pw.x + .12 * sin(t * .18)) * 1.25;
  float ridge = exp(-band * band);
  float h = (w1 + w2) * .45 + ridge * (.95 + .35 * sin(pw.x * 2. + t * .35));
  vec3 q = vec3(p.x + m.x * .25, h * .62, p.y);
  float cx = cos(ax + m.y * .08), sx = sin(ax + m.y * .08);
  q = vec3(q.x, q.y * cx - q.z * sx, q.y * sx + q.z * cx);
  q.z += 3.3;
  gl_Position = vec4(q.x * 1.85 / asp, q.y * 1.85, q.z * .1, q.z);
  ef = smoothstep(0., .03, a.x) * smoothstep(1., .97, a.x) * smoothstep(0., .2, a.y) * smoothstep(1., .8, a.y);
  float r = hash(a * 91.7);
  v = clamp(h * .75 + ridge * .5 + .15, 0., 1.);
  tw = .55 + .45 * sin(t * 1.6 + r * 6.283);
  gl_PointSize = (1.0 + v * 1.9 + r * .9) * dpr * (3.1 / q.z);
}`;
const FS = `
precision mediump float;
varying float v;
varying float tw;
varying float ef;
void main(){
  float d = length(gl_PointCoord - .5);
  float a = smoothstep(.5, .08, d);
  vec3 low = vec3(.50, .30, .16);
  vec3 high = vec3(1., .93, .82);
  vec3 c = mix(low, high, v * v);
  gl_FragColor = vec4(c, a * (.28 + .72 * v) * tw * ef);
}`;

/** Café-toned particle wave. Raw WebGL, one draw call, pauses off-screen / hidden / reduced-motion. */
export default function ParticleWave({ className }: { className?: string }) {
  const ref = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const cv = ref.current;
    if (!cv) return;
    const gl = cv.getContext("webgl", { antialias: false, alpha: true, powerPreference: "low-power" });
    if (!gl) return;
    const sh = (type: number, src: string) => {
      const s = gl.createShader(type)!;
      gl.shaderSource(s, src);
      gl.compileShader(s);
      return s;
    };
    const pr = gl.createProgram()!;
    gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS));
    gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS));
    gl.linkProgram(pr);
    if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) return;
    gl.useProgram(pr);

    const small = window.innerWidth < 760;
    const NX = small ? 190 : 380, NY = small ? 86 : 140;
    const pts = new Float32Array(NX * NY * 2);
    let k = 0;
    for (let j = 0; j < NY; j++)
      for (let i = 0; i < NX; i++) {
        pts[k++] = (i + Math.random() * 0.9) / NX;
        pts[k++] = (j + Math.random() * 0.9) / NY;
      }
    const buf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, pts, gl.STATIC_DRAW);
    const loc = gl.getAttribLocation(pr, "a");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 2, gl.FLOAT, false, 0, 0);
    const U = (n: string) => gl.getUniformLocation(pr, n);
    const uT = U("t"), uAsp = U("asp"), uDpr = U("dpr"), uAx = U("ax"), uM = U("m");
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE);
    gl.clearColor(0, 0, 0, 0);

    const dpr = Math.min(window.devicePixelRatio || 1, 1.5);
    const resize = () => {
      const w = cv.clientWidth, h = cv.clientHeight;
      cv.width = Math.max(1, Math.round(w * dpr));
      cv.height = Math.max(1, Math.round(h * dpr));
      gl.viewport(0, 0, cv.width, cv.height);
      gl.uniform1f(uAsp, w / Math.max(1, h));
      gl.uniform1f(uDpr, dpr);
      // portrait screens look further down on the wave so it fills the frame
      gl.uniform1f(uAx, w / h < 0.8 ? -0.82 : -0.98);
    };
    resize();
    const ro = new ResizeObserver(resize);
    ro.observe(cv);

    const mouse = { x: 0, y: 0, tx: 0, ty: 0 };
    const onMove = (e: PointerEvent) => {
      mouse.tx = (e.clientX / window.innerWidth - 0.5) * 2;
      mouse.ty = (e.clientY / window.innerHeight - 0.5) * 2;
    };
    window.addEventListener("pointermove", onMove, { passive: true });

    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    let visible = true;
    const io = new IntersectionObserver(([e]) => (visible = e.isIntersecting), { threshold: 0 });
    io.observe(cv);

    let raf = 0;
    const t0 = performance.now();
    const draw = (time: number) => {
      mouse.x += (mouse.tx - mouse.x) * 0.04;
      mouse.y += (mouse.ty - mouse.y) * 0.04;
      gl.uniform1f(uT, time);
      gl.uniform2f(uM, mouse.x, mouse.y);
      gl.clear(gl.COLOR_BUFFER_BIT);
      gl.drawArrays(gl.POINTS, 0, NX * NY);
    };
    const loop = (now: number) => {
      raf = requestAnimationFrame(loop);
      if (!visible || document.hidden) return;
      draw((now - t0) / 1000 + 4);
    };
    if (reduce) draw(6);
    else raf = requestAnimationFrame(loop);

    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
      io.disconnect();
      window.removeEventListener("pointermove", onMove);
      gl.getExtension("WEBGL_lose_context")?.loseContext();
    };
  }, []);

  return <canvas ref={ref} className={className} aria-hidden="true" />;
}
