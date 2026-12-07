package com.darktone.cam

/** Los mismos shaders de la version web, adaptados a OpenGL ES 2.0 de Android. */
object Shaders {

    /** Vertice generico: un cuadrilatero que cubre toda la pantalla. */
    const val VS = """
attribute vec2 a_pos;
varying vec2 v_uv;
void main(){ v_uv = a_pos * 0.5 + 0.5; gl_Position = vec4(a_pos, 0.0, 1.0); }
"""

    /** Vertice de la camara: aplica la matriz de la SurfaceTexture y el recorte de encuadre. */
    const val VS_OES = """
attribute vec2 a_pos;
varying vec2 v_uv;
uniform mat4 u_st;
uniform mat2 u_rot;
uniform vec2 u_fit;
void main(){
  vec2 p = a_pos * 0.5;              // punto centrado en la pantalla
  p = u_rot * p;                     // el sensor entrega la imagen tumbada
  p = p * u_fit + 0.5;               // recorte centrado, ya dentro de 0..1
  v_uv = (u_st * vec4(p, 0.0, 1.0)).xy;
  gl_Position = vec4(a_pos, 0.0, 1.0);
}
"""

    /** Copia el fotograma de la camara (textura externa) a una textura normal. */
    const val FS_OES = """
#extension GL_OES_EGL_image_external : require
precision mediump float;
varying vec2 v_uv;
uniform samplerExternalOES u_cam;
void main(){ gl_FragColor = texture2D(u_cam, v_uv); }
"""

    /** Copia simple, para subir un mapa de bits al mismo canal. */
    const val FS_COPY = """
precision mediump float;
varying vec2 v_uv;
uniform sampler2D u_src;
void main(){ gl_FragColor = texture2D(u_src, v_uv); }
"""

    /** Volcado a pantalla: respeta la proporcion de la foto y voltea en vertical. */
    const val VS_BLIT = """
attribute vec2 a_pos;
varying vec2 v_uv;
uniform vec2 u_escala;
uniform float u_flip;
void main(){
  vec2 uv = a_pos * 0.5 + 0.5;
  v_uv = vec2(uv.x, mix(uv.y, 1.0 - uv.y, u_flip));
  gl_Position = vec4(a_pos * u_escala, 0.0, 1.0);
}
"""

    /** Gaussiano separable de 9 muestras. Dos pasadas: horizontal y vertical. */
    const val FS_BLUR = """
precision highp float;
varying vec2 v_uv;
uniform sampler2D u_src;
uniform vec2 u_dir;
void main(){
  vec2 b = v_uv;
  vec3 s = vec3(0.0);
  s += texture2D(u_src, clamp(b - u_dir*4.0, 0.001, 0.999)).rgb * 0.028;
  s += texture2D(u_src, clamp(b - u_dir*3.0, 0.001, 0.999)).rgb * 0.065;
  s += texture2D(u_src, clamp(b - u_dir*2.0, 0.001, 0.999)).rgb * 0.121;
  s += texture2D(u_src, clamp(b - u_dir,     0.001, 0.999)).rgb * 0.175;
  s += texture2D(u_src, b).rgb                                  * 0.222;
  s += texture2D(u_src, clamp(b + u_dir,     0.001, 0.999)).rgb * 0.175;
  s += texture2D(u_src, clamp(b + u_dir*2.0, 0.001, 0.999)).rgb * 0.121;
  s += texture2D(u_src, clamp(b + u_dir*3.0, 0.001, 0.999)).rgb * 0.065;
  s += texture2D(u_src, clamp(b + u_dir*4.0, 0.001, 0.999)).rgb * 0.028;
  gl_FragColor = vec4(s, 1.0);
}
"""

    /** El filtro completo. Portado linea por linea desde la version web. */
    const val FS_MAIN = """
precision highp float;
varying vec2 v_uv;
uniform sampler2D u_tex;
uniform sampler2D u_blur;
uniform vec2 u_texel;
uniform float u_exposure, u_contrast, u_highlights, u_shadows, u_whites, u_blacks;
uniform float u_temp, u_tint, u_sat, u_vib, u_fade, u_vignette, u_grain, u_seed;
uniform float u_sharp, u_clarity, u_denoise, u_hdr, u_roll, u_gamut;
uniform float u_bloom, u_mist, u_ca, u_dof;
uniform vec3 u_shTint, u_hlTint;

float luma(vec3 c){ return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
float rnd(vec2 p){ return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

vec3 rolloff(vec3 x, float amt){
  const float k = 0.88;
  vec3 y = min(x, vec3(k)) + (1.0-k) * (1.0 - exp(-max(x - k, 0.0) / (1.0-k)));
  return mix(x, y, amt);
}

void main(){
  vec2 uv = v_uv;
  vec3 base = texture2D(u_tex, uv).rgb;

  if(u_ca > 0.003){
    vec2 dca = (uv - 0.5) * u_ca * 0.010;
    base.r = texture2D(u_tex, clamp(uv + dca, 0.001, 0.999)).r;
    base.b = texture2D(u_tex, clamp(uv - dca, 0.001, 0.999)).b;
  }

  vec2 t = u_texel;
  /* Gaussiano 3x3 completo: pesa las ocho direcciones, no solo la cruz.
     Con solo cuatro vecinos en cruz los bordes inclinados salen escalonados. */
  vec3 sN  = texture2D(u_tex, uv + vec2(0.0,  t.y)).rgb;
  vec3 sS  = texture2D(u_tex, uv + vec2(0.0, -t.y)).rgb;
  vec3 sE  = texture2D(u_tex, uv + vec2( t.x, 0.0)).rgb;
  vec3 sW  = texture2D(u_tex, uv + vec2(-t.x, 0.0)).rgb;
  vec3 sNE = texture2D(u_tex, uv + vec2( t.x,  t.y)).rgb;
  vec3 sNW = texture2D(u_tex, uv + vec2(-t.x,  t.y)).rgb;
  vec3 sSE = texture2D(u_tex, uv + vec2( t.x, -t.y)).rgb;
  vec3 sSW = texture2D(u_tex, uv + vec2(-t.x, -t.y)).rgb;
  vec3 b1 = (base*4.0 + (sN+sS+sE+sW)*2.0 + (sNE+sNW+sSE+sSW)) * 0.0625;

  vec3 wide = texture2D(u_blur, uv).rgb;

  float lb = luma(base);
  float d1 = lb - luma(b1);
  /* puerta de ruido algo mas alta: a resolucion completa el detalle de un pixel
     es casi todo ruido del sensor, y amplificarlo es lo que marca las esquinas */
  float edge = smoothstep(0.006, 0.055, abs(d1));

  vec3 c = mix(mix(b1, base, 0.30), base, clamp(max(edge, 1.0 - u_denoise), 0.0, 1.0));
  c += vec3(d1 * u_sharp * 0.85 * edge);
  c = clamp(c, 0.0, 1.0);

  if(u_dof > 0.003){
    float dd = distance(v_uv, vec2(0.5));
    c = mix(c, wide, clamp(u_dof * smoothstep(0.18, 0.78, dd), 0.0, 1.0));
  }
  c = clamp(c, 0.0, 1.0);

  c *= exp2(u_exposure);
  c.r *= 1.0 + u_temp*0.30;
  c.b *= 1.0 - u_temp*0.30;
  c.g *= 1.0 + u_tint*0.20;
  c = max(c, 0.0);

  float ll = luma(wide) * exp2(u_exposure);

  if(u_hdr > 0.003){
    float lift = 1.0 + u_hdr * 0.65 * (1.0 - smoothstep(0.02, 0.45, ll));
    float hold = 1.0 - u_hdr * 0.22 * smoothstep(0.52, 1.0, ll);
    c *= lift * hold;
    c += (luma(c) - ll) * u_hdr * 0.12;
    c = max(c, 0.0);
  }

  if(u_clarity > 0.003){
    float lc = luma(c);
    float mid = max(1.0 - abs(lc - 0.5) * 1.35, 0.0);
    c += vec3((lc - ll) * u_clarity * 0.65 * mid);
    c = max(c, 0.0);
  }

  float l = luma(c);
  c += c * u_highlights * smoothstep(0.45, 1.0, l) * 0.9;
  c += u_shadows * (1.0 - smoothstep(0.0, 0.50, l)) * 0.32;
  c += u_whites  * smoothstep(0.60, 1.0, l) * 0.28;
  c += u_blacks  * (1.0 - smoothstep(0.0, 0.32, l)) * 0.28;

  c = (c - 0.5) * (1.0 + u_contrast) + 0.5;
  c = max(c, 0.0);
  c = rolloff(c, u_roll);
  c = c * (1.0 - u_fade) + u_fade * 0.17;

  {
    vec3 w = wide * exp2(u_exposure);
    float lw = clamp(luma(w), 0.0, 1.0);
    c += w * u_mist * 0.42 * smoothstep(0.20, 1.0, lw);
    c += vec3(1.0, 0.68, 0.48) * max(lw - 0.58, 0.0) * u_bloom * 1.9;
  }

  float l2 = clamp(luma(c), 0.0, 1.0);
  c += u_shTint * (1.0 - smoothstep(0.0, 0.60, l2));
  c += u_hlTint * smoothstep(0.40, 1.0, l2);
  c = max(c, 0.0);

  float mx = max(c.r, max(c.g, c.b)), mn = min(c.r, min(c.g, c.b));
  float s = clamp(mx - mn, 0.0, 1.0);
  float skin = smoothstep(0.02, 0.22, c.r - c.g) * smoothstep(0.0, 0.18, c.g - c.b);
  float lg = luma(c);
  if(u_gamut > 0.003){
    float g = u_gamut * (1.0 - 0.72 * skin);
    c = mix(vec3(lg), c, clamp(1.0 + g * (0.35 + s*1.45), 0.0, 3.0));
    lg = luma(c);
  }

  c = mix(vec3(lg), c, clamp(1.0 + u_vib * (1.0 - s), 0.0, 3.0));
  lg = luma(c);
  c = mix(vec3(lg), c, clamp(1.0 + u_sat, 0.0, 3.0));

  float d = distance(v_uv, vec2(0.5));
  c *= 1.0 - u_vignette * smoothstep(0.22, 0.92, d);

  float n = rnd(v_uv + u_seed) - 0.5;
  c += n * u_grain * (1.0 - clamp(luma(c), 0.0, 1.0) * 0.55);

  gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
"""
}
