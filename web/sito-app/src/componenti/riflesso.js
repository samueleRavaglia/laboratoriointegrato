// Disegna il "metallo spazzolato" delle card con WebGL2.
// Il browser regge poche tele WebGL insieme: qui ce n'è una sola, nascosta, che disegna una card
// alla volta e copia il risultato nella tela normale (2D) della card. Così le card possono essere quante si vuole.
//
// Adattato dal componente "ReflectiveCard" (preso da fuori: indicare qui la fonte), togliendo webcam,
// video e tema chiaro. Se WebGL2 manca, la card resta con lo sfondo sfumato del CSS.

const VERTICI = `#version 300 es
in vec2 aPosition;
out vec2 vUv;
void main() {
  vUv = aPosition * 0.5 + 0.5;
  gl_Position = vec4(aPosition, 0.0, 1.0);
}`;

// Per ogni punto: forma arrotondata, bordo smussato, graffi della spazzolatura, poi il riflesso di
// luci immaginarie (una "stanza") e il bagliore che segue il mouse.
const PIASTRA = `#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uSize;
uniform float uRadius;
uniform float uScale;
uniform mat3 uRotate;
uniform vec3 uTint;
uniform float uGlare;
uniform vec2 uPointer;

const float VIEW = 900.0;
const float BLUR = 6.0;
const float ROUGH = 0.3;
const float WARP = 0.6;
const float SHINE = 0.8;
const float BEVEL = 3.0;

float hash(vec2 p) {
  vec3 p3 = fract(vec3(p.xyx) * 0.1031);
  p3 += dot(p3, p3.yzx + 33.33);
  return fract((p3.x + p3.y) * p3.z);
}

vec2 hash2(vec2 p) {
  vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.103, 0.0973));
  p3 += dot(p3, p3.yzx + 33.33);
  return fract((p3.xx + p3.yz) * p3.zy) * 2.0 - 1.0;
}

// pendenza di un rumore morbido: serve per le ondulazioni della lamiera
vec2 slopeNoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
  vec2 du = 30.0 * f * f * (f * (f - 2.0) + 1.0);
  vec2 ga = hash2(i);
  vec2 gb = hash2(i + vec2(1.0, 0.0));
  vec2 gc = hash2(i + vec2(0.0, 1.0));
  vec2 gd = hash2(i + vec2(1.0, 1.0));
  float va = dot(ga, f);
  float vb = dot(gb, f - vec2(1.0, 0.0));
  float vc = dot(gc, f - vec2(0.0, 1.0));
  float vd = dot(gd, f - vec2(1.0, 1.0));
  float k = va - vb - vc + vd;
  return ga + u.x * (gb - ga) + u.y * (gc - ga) + u.x * u.y * (ga - gb - gc + gd) + du * (u.yx * k + vec2(vb, vc) - va);
}

float valueNoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  vec2 u = f * f * (3.0 - 2.0 * f);
  float a = hash(i);
  float b = hash(i + vec2(1.0, 0.0));
  float c = hash(i + vec2(0.0, 1.0));
  float d = hash(i + vec2(1.0, 1.0));
  return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float erfApprox(float x) {
  float x2 = x * x;
  return sign(x) * sqrt(1.0 - exp(-x2 * (1.2732395 + 0.147 * x2) / (1.0 + 0.147 * x2)));
}

// striscia di luce con i bordi sfumati
float band(float x, float halfWidth, float sigma) {
  float s = 1.4142136 * max(sigma, 0.0001);
  return 0.5 * (erfApprox((x + halfWidth) / s) - erfApprox((x - halfWidth) / s));
}

float strip(vec2 q, vec2 center, vec2 dir, float halfWidth, vec2 sigma) {
  vec2 normal = vec2(-dir.y, dir.x);
  return band(dot(q - center, normal), halfWidth, length(sigma * normal));
}

const vec2 SWEEP = vec2(0.5, 0.86);

float softbox(vec2 q, vec2 sigma) {
  float key = strip(q, vec2(-0.1, -0.16), normalize(SWEEP), 0.022, sigma + 0.018);
  float top = band(q.y + 0.6, 0.12, sigma.y + 0.05);
  float side = band(q.x - 0.46, 0.05, sigma.x + 0.05);
  return key + top * 0.8 + side * 0.35;
}

float room(vec2 q, vec2 sigma) {
  float fall = smoothstep(-0.55, 0.5, q.y);
  float flag = strip(q, vec2(0.24, -0.02), normalize(SWEEP), 0.09, sigma + 0.08);
  return mix(0.85, 0.12, fall) * (1.0 - 0.6 * flag);
}

void main() {
  vec2 p = vec2(vUv.x - 0.5, 0.5 - vUv.y) * uSize;
  vec2 halfSize = uSize * 0.5;
  float r = min(uRadius, min(halfSize.x, halfSize.y));
  vec2 corner = abs(p) - halfSize + r;
  vec2 side = vec2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
  float d;
  vec2 outward;
  if (corner.x > 0.0 && corner.y > 0.0) {
    d = length(corner) - r;
    outward = normalize(corner) * side;
  } else if (corner.x > corner.y) {
    d = corner.x - r;
    outward = vec2(side.x, 0.0);
  } else {
    d = corner.y - r;
    outward = vec2(0.0, side.y);
  }
  float coverage = clamp(0.5 - d * uScale, 0.0, 1.0);

  float chamfer = 1.0 - smoothstep(0.0, BEVEL, -d);
  vec2 slope = outward * chamfer;

  vec2 wp = p / 220.0;
  vec2 ripple = (slopeNoise(wp) + slopeNoise(wp * 2.07 + 13.7) * 0.5) * WARP;
  slope += ripple * 0.008;

  float grain = valueNoise(vec2(p.x * 0.008, p.y * 0.55)) * 0.45 + valueNoise(vec2(p.x * 0.019 + 3.7, p.y * 0.23)) * 0.35 + valueNoise(vec2(p.x * 0.004 + 9.2, p.y * 0.09)) * 0.2;
  float brush = ROUGH * ROUGH;
  slope.y += (grain - 0.5) * brush * 0.004;

  vec3 normal = uRotate * normalize(vec3(slope, 1.0));
  vec3 position = uRotate * vec3(p, 0.0);
  vec3 view = normalize(position - vec3(0.0, 0.0, VIEW));
  vec3 bounce = reflect(view, normal);
  vec2 q = bounce.xy / max(bounce.z, 0.2);

  vec2 footprint = fwidth(q);
  vec2 sigma = sqrt(vec2(BLUR / VIEW) * vec2(BLUR / VIEW) + footprint * footprint * 0.5);
  sigma += vec2(0.004, 0.05) * ROUGH;

  float scene = room(q, sigma) * (1.0 + (grain - 0.5) * brush * 0.3);

  vec2 toPointer = (uPointer - p) / (120.0 + BLUR * 4.0);
  vec2 spread = toPointer * vec2(1.0, 1.0 / (1.0 + 2.5 * ROUGH));
  float reach = dot(spread, spread);
  float glint = max(1.0 + 3.0 * dot(slope, toPointer), 0.0);
  float glare = (exp(-reach * 1.6) + exp(-reach * 0.35) * 0.15) * glint * uGlare * (1.0 + 0.8 * (grain - 0.5) * brush);
  float highlight = softbox(q, sigma) * SHINE + glare;

  vec3 color = vec3(0.005, 0.005, 0.006) + uTint * (scene * 0.05 + highlight * 0.3);
  color = min(color, 0.7) + 0.3 * (1.0 - exp(-max(color - 0.7, 0.0) / 0.3));
  color = pow(clamp(color, 0.0, 1.0), vec3(1.0 / 2.2));
  color = clamp(color + (hash(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
  fragColor = vec4(color * coverage, coverage);
}`;

let motore = null;

function compila(gl, tipo, sorgente) {
  const shader = gl.createShader(tipo);
  gl.shaderSource(shader, sorgente);
  gl.compileShader(shader);
  if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) console.error(gl.getShaderInfoLog(shader));
  return shader;
}

function creaMotore() {
  const tela = document.createElement("canvas");
  const gl = tela.getContext("webgl2", { alpha: true, premultipliedAlpha: true, antialias: false, depth: false });
  if (!gl) return null;

  const programma = gl.createProgram();
  gl.attachShader(programma, compila(gl, gl.VERTEX_SHADER, VERTICI));
  gl.attachShader(programma, compila(gl, gl.FRAGMENT_SHADER, PIASTRA));
  gl.bindAttribLocation(programma, 0, "aPosition");
  gl.linkProgram(programma);
  if (!gl.getProgramParameter(programma, gl.LINK_STATUS)) {
    console.error(gl.getProgramInfoLog(programma));
    return null;
  }

  // un solo triangolo grande che copre tutta la tela
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
  gl.enableVertexAttribArray(0);
  gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  gl.useProgram(programma);

  const u = {};
  for (const nome of ["uSize", "uRadius", "uScale", "uRotate", "uTint", "uGlare", "uPointer"]) {
    u[nome] = gl.getUniformLocation(programma, nome);
  }
  return { tela, gl, u, rotazione: new Float32Array(9) };
}

/** Colore "#rrggbb" → tinta per lo shader, schiarita un poco e portata in valori lineari. */
export function tintaDa(colore) {
  const hex = /^#([0-9a-f]{6})$/i.exec(colore.trim());
  const canali = hex ? [0, 2, 4].map((i) => parseInt(hex[1].slice(i, i + 2), 16) / 255) : [1, 1, 1];
  return canali.map((c) => Math.pow(0.2 + c * 0.8, 2.2));
}

/** Disegna una card dentro la sua tela 2D (che ha già le dimensioni giuste in pixel). */
export function disegnaRiflesso(destinazione, { largo, alto, raggio, tinta, rotazioneX, rotazioneY, bagliore, puntoX, puntoY }) {
  if (!motore || motore.gl.isContextLost()) motore = creaMotore();
  if (!motore) return;
  const { tela, gl, u, rotazione } = motore;
  const w = destinazione.width;
  const h = destinazione.height;
  if (tela.width < w || tela.height < h) {
    tela.width = Math.max(tela.width, w);
    tela.height = Math.max(tela.height, h);
  }

  const cx = Math.cos(rotazioneX);
  const sx = Math.sin(rotazioneX);
  const cy = Math.cos(rotazioneY);
  const sy = Math.sin(rotazioneY);
  rotazione.set([cy, sx * sy, -cx * sy, 0, cx, sx, sy, -sx * cy, cx * cy]);

  gl.viewport(0, 0, w, h);
  gl.uniform2f(u.uSize, largo, alto);
  gl.uniform1f(u.uRadius, raggio);
  gl.uniform1f(u.uScale, w / largo);
  gl.uniformMatrix3fv(u.uRotate, false, rotazione);
  gl.uniform3fv(u.uTint, tinta);
  gl.uniform1f(u.uGlare, bagliore);
  gl.uniform2f(u.uPointer, puntoX, puntoY);
  gl.drawArrays(gl.TRIANGLES, 0, 3);

  const pennello = destinazione.getContext("2d");
  pennello.clearRect(0, 0, w, h);
  // WebGL conta le righe dal basso: il pezzo appena disegnato sta in fondo alla tela nascosta
  pennello.drawImage(tela, 0, tela.height - h, w, h, 0, 0, w, h);
}
