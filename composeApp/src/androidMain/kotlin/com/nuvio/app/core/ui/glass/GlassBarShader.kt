package com.nuvio.app.core.ui.glass

internal const val GlassBarShader = """
uniform shader backdrop;
uniform float2 resolution;
uniform float density;
uniform float outset;
uniform float cornerRadius;
uniform float specStrength;
uniform float adaptiveTint;
uniform float4 tintColor;
uniform float dimAmount;
uniform float satFactor;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 p = coord - float2(outset, outset);
    float2 viewSize = max(resolution - float2(outset * 2.0, outset * 2.0), float2(1.0));
    if (p.x < 0.0 || p.y < 0.0 || p.x > viewSize.x || p.y > viewSize.y) {
        return half4(0.0);
    }

    float2 halfSize = viewSize * 0.5;
    float r = clamp(cornerRadius > 0.0 ? cornerRadius : halfSize.y, 1.0, min(halfSize.x, halfSize.y));
    float d = sdRoundedBox(p - halfSize, halfSize, r);

    // 1.5px SDF anti-aliased coverage
    float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
    if (cov <= 0.004) {
        return half4(0.0);
    }

    // Screen-space outward normal via SDF finite difference
    float2 n = float2(
        sdRoundedBox(p + float2(1.0, 0.0) - halfSize, halfSize, r) - sdRoundedBox(p - float2(1.0, 0.0) - halfSize, halfSize, r),
        sdRoundedBox(p + float2(0.0, 1.0) - halfSize, halfSize, r) - sdRoundedBox(p - float2(0.0, 1.0) - halfSize, halfSize, r)
    );
    float nLen = length(n);
    n = nLen > 0.0001 ? n / nLen : float2(0.0, -1.0);

    // Exact QWEA0/Liquid-Glass-Android bevel & inverse-power gravitational-lens profile
    float shortSide = min(viewSize.x, viewSize.y);
    float bevel = clamp(shortSide * 0.30, 8.0 * density, 28.0 * density);
    float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
    float falloff = 2.0;
    float gB = 0.04; // pow(5.0, -2.0)
    float slope = (pow(1.0 + 4.0 * t, -falloff) - gB) / (1.0 - gB);

    // Non-folding monotonic refraction cap (monoCap) + inward sampling (-1.0)
    float monoCap = bevel * (1.0 - gB) / (4.0 * falloff);
    float refr = min(shortSide * 0.35, monoCap);
    float2 offset = n * (-slope * refr);

    // 3-channel chromatic dispersion along normal
    float dispersion = 0.12;
    float2 lo = float2(outset + 1.0, outset + 1.0);
    float2 hi = max(float2(outset, outset) + viewSize - float2(1.0, 1.0), lo);
    float2 cR = clamp(coord + offset * (1.0 - dispersion * slope), lo, hi);
    float2 cG = clamp(coord + offset, lo, hi);
    float2 cB = clamp(coord + offset * (1.0 + dispersion * slope), lo, hi);

    // Normal-direction rim softening (3-tap)
    float rimSoft = 1.5 * density;
    float3 col;
    if (rimSoft > 0.01 && slope > 0.001) {
        float2 sm = n * (rimSoft * slope);
        float2 cR1 = clamp(cR - sm, lo, hi);
        float2 cR2 = clamp(cR + sm, lo, hi);
        float2 cG1 = clamp(cG - sm, lo, hi);
        float2 cG2 = clamp(cG + sm, lo, hi);
        float2 cB1 = clamp(cB - sm, lo, hi);
        float2 cB2 = clamp(cB + sm, lo, hi);
        col = float3(
            (backdrop.eval(cR).r + backdrop.eval(cR1).r + backdrop.eval(cR2).r) / 3.0,
            (backdrop.eval(cG).g + backdrop.eval(cG1).g + backdrop.eval(cG2).g) / 3.0,
            (backdrop.eval(cB).b + backdrop.eval(cB1).b + backdrop.eval(cB2).b) / 3.0
        );
    } else {
        col = float3(backdrop.eval(cR).r, backdrop.eval(cG).g, backdrop.eval(cB).b);
    }

    // Non-linear vibrancy saturation curve (exact QWEA0/Liquid-Glass-Android)
    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    if (satFactor <= 1.0) {
        col = mix(float3(lum), col, satFactor);
    } else {
        float satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
        float room = 1.0 - smoothstep(0.2, 0.85, satNow);
        float hl = 1.0 - smoothstep(0.75, 0.98, lum);
        float amount = 1.0 + (satFactor - 1.0) * mix(0.3, 1.0, room * hl);
        col = clamp(mix(float3(lum), col, amount), float3(0.0), float3(1.0));
    }

    // Adaptive Tint (Regular) vs Base Tint + Dim (Clear)
    if (adaptiveTint > 0.5) {
        float lumT = dot(col, float3(0.2126, 0.7152, 0.0722));
        float e = smoothstep(0.35, 0.75, lumT);
        col = mix(col, float3(1.0 - e), 0.14 + 0.08 * e);
    } else {
        col = mix(col, tintColor.rgb, tintColor.a);
    }
    col = col * (1.0 - dimAmount);

    // Exact iOS 26/27 directional specular rim lighting (symmetric internal reflection + lit glow)
    float2 lightDir = normalize(float2(-0.6, -0.8));
    float facing = dot(n, -lightDir);
    float lobeF = pow(max(facing, 0.0), 4.5);
    float lobeB = pow(max(-facing, 0.0), 4.5);

    float bandW = clamp(bevel * 0.3, 2.0 * density, 6.0 * density);
    float glowIn = clamp((-d - 1.0 * density) / (2.0 * density), 0.0, 1.0);
    float glow = glowIn * pow(clamp(1.0 - (-d - 3.0 * density) / bandW, 0.0, 1.0), 1.5) * cov;
    float hair = clamp(1.0 - abs(d + 1.0 * density) / (2.0 * density), 0.0, 1.0) * cov;
    float spec = (hair * 0.70 * (lobeF + lobeB) + glow * 0.10 * lobeF) * specStrength;
    col = clamp(col + float3(spec), float3(0.0), float3(1.0));

    return half4(half3(col * cov), half(cov));
}
"""
