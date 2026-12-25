package com.nuvio.app.core.ui.glass

internal const val GlassBarShader = """
uniform shader backdrop;
uniform float2 resolution;
uniform float density;
uniform float outset;
uniform float cornerRadius;
uniform float4 shape1;
uniform float4 shape2;
uniform float radius2;
uniform float blendK;
uniform float specStrength;
uniform float adaptiveTint;
uniform float4 tintColor;
uniform float dimAmount;
uniform float satFactor;
uniform float isLightMode;
uniform float refractionStrength;
uniform float glassStrength;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float sminPoly(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float lensSDF(float2 p, float2 viewSize) {
    float2 b1;
    float2 c1;
    float r1;
    if (shape1.z > 0.5) {
        c1 = shape1.xy;
        b1 = shape1.zw;
        r1 = clamp(cornerRadius > 0.0 ? cornerRadius : b1.y, 1.0, min(b1.x, b1.y));
    } else {
        b1 = viewSize * 0.5;
        c1 = b1;
        r1 = clamp(cornerRadius > 0.0 ? cornerRadius : b1.y, 1.0, min(b1.x, b1.y));
    }
    float d = sdRoundedBox(p - c1, b1, r1);
    if (shape2.z > 0.5) {
        float r2 = clamp(radius2 > 0.0 ? radius2 : shape2.w, 1.0, min(shape2.z, shape2.w));
        float d2 = sdRoundedBox(p - shape2.xy, shape2.zw, r2);
        d = (blendK > 0.5) ? sminPoly(d, d2, blendK) : min(d, d2);
    }
    return d;
}

half4 main(float2 coord) {
    float2 p = coord - float2(outset, outset);
    float2 viewSize = max(resolution - float2(outset * 2.0, outset * 2.0), float2(1.0));

    float d = lensSDF(p, viewSize);

    // 1.5px SDF anti-aliased coverage
    float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
    if (cov <= 0.004) {
        return half4(0.0);
    }

    // Screen-space outward normal via SDF finite difference
    float2 n = float2(
        lensSDF(p + float2(1.0, 0.0), viewSize) - lensSDF(p - float2(1.0, 0.0), viewSize),
        lensSDF(p + float2(0.0, 1.0), viewSize) - lensSDF(p - float2(0.0, 1.0), viewSize)
    );
    float nLen = length(n);
    n = nLen > 0.0001 ? n / nLen : float2(0.0, -1.0);

    // Optical bevel & inverse-power gravitational-lens profile scaled by refractionStrength
    float activeHeight = (shape1.z > 0.5) ? (shape1.w * 2.0) : viewSize.y;
    float shortSide = min(viewSize.x, activeHeight);
    float bevel = clamp(shortSide * 0.30, 8.0 * density, 26.0 * density);
    float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
    float falloff = 2.0;
    float gB = 0.04; // pow(5.0, -2.0)
    float slope = (pow(1.0 + 4.0 * t, -falloff) - gB) / (1.0 - gB);

    // Non-folding monotonic refraction cap (monoCap) + inward sampling (-1.0)
    float monoCap = bevel * (1.0 - gB) / (4.0 * falloff);
    float refr = min(shortSide * 0.35, monoCap) * clamp(refractionStrength, 0.0, 1.5);
    float2 offset = n * (-slope * refr);

    // Fast 3-channel chromatic dispersion along normal
    float dispersion = 0.14 * clamp(refractionStrength, 0.0, 1.5);
    float2 lo = float2(1.0, 1.0);
    float2 hi = max(resolution - float2(1.0, 1.0), lo);
    float2 cR = clamp(coord + offset * (1.0 - dispersion * slope), lo, hi);
    float2 cG = clamp(coord + offset, lo, hi);
    float2 cB = clamp(coord + offset * (1.0 + dispersion * slope), lo, hi);

    float3 col = float3(
        backdrop.eval(cR).r,
        backdrop.eval(cG).g,
        backdrop.eval(cB).b
    );

    // Non-linear vibrancy saturation curve modulated by glassStrength
    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    float effectiveSat = mix(1.0, satFactor, clamp(glassStrength, 0.0, 1.0));
    if (effectiveSat <= 1.0) {
        col = mix(float3(lum), col, effectiveSat);
    } else {
        float satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
        float room = 1.0 - smoothstep(0.2, 0.85, satNow);
        float hl = 1.0 - smoothstep(0.75, 0.98, lum);
        float amount = 1.0 + (effectiveSat - 1.0) * mix(0.3, 1.0, room * hl);
        col = clamp(mix(float3(lum), col, amount), float3(0.0), float3(1.0));
    }

    // Material tinting: Clear optical glass (iOS 27 style)
    if (adaptiveTint > 0.5) {
        if (isLightMode > 0.5) {
            col = mix(col, float3(0.97, 0.985, 1.0), 0.22 * clamp(glassStrength, 0.2, 1.0));
        } else {
            float lumT = dot(col, float3(0.2126, 0.7152, 0.0722));
            float e = smoothstep(0.35, 0.75, lumT);
            col = mix(col, float3(1.0 - e), (0.06 + 0.06 * e) * clamp(glassStrength, 0.2, 1.0));
        }
    } else {
        col = mix(col, tintColor.rgb, tintColor.a * clamp(glassStrength, 0.2, 1.0));
    }
    col = col * (1.0 - clamp(dimAmount, 0.0, 0.88));

    // Subtle clear-glass top Fresnel sheen so the navbar remains distinguishable even at 0% strength/opacity
    float fresnelRim = clamp(1.0 - (-d) / max(bevel * 0.55, 1.0), 0.0, 1.0);
    float topSheen = clamp(-n.y * 0.5 + 0.5, 0.0, 1.0) * 0.065;
    col = clamp(col + float3(topSheen + fresnelRim * 0.045), float3(0.0), float3(1.0));

    // iOS 27 directional specular rim lighting + continuous 360-degree optical edge definition
    float2 lightDir = normalize(float2(-0.6, -0.8));
    float facing = dot(n, -lightDir);
    float lobeF = pow(max(facing, 0.0), 4.5);
    float lobeB = pow(max(-facing, 0.0), 4.5);

    float bandW = clamp(bevel * 0.3, 2.0 * density, 6.0 * density);
    float glowIn = clamp((-d - 1.0 * density) / (2.0 * density), 0.0, 1.0);
    float glow = glowIn * pow(clamp(1.0 - (-d - 3.0 * density) / bandW, 0.0, 1.0), 1.5) * cov;
    float hair = clamp(1.0 - abs(d + 1.0 * density) / (2.0 * density), 0.0, 1.0) * cov;
    float effectiveSpec = max(specStrength, 0.34);
    float strengthScale = 0.48 + 0.52 * clamp(glassStrength, 0.0, 1.0);
    float baseRim = hair * 0.26;
    float spec = (baseRim + hair * 0.76 * (lobeF + lobeB) + glow * 0.18 * lobeF) * effectiveSpec * strengthScale;

    if (isLightMode > 0.5 && adaptiveTint > 0.5) {
        float edgeShade = hair * (1.0 - max(lobeF, lobeB)) * 0.09 * effectiveSpec;
        col = clamp(col - float3(edgeShade) + float3(spec), float3(0.0), float3(1.0));
    } else {
        col = clamp(col + float3(spec), float3(0.0), float3(1.0));
    }

    return half4(half3(col * cov), half(cov));
}
"""

internal const val ActiveLensShader = """
uniform shader content;
uniform float2 resolution;
uniform float density;
uniform float4 lensRect;
uniform float cornerRadius;
uniform float liftAmount;
uniform float travelSpeed;
uniform float refractionStrength;
uniform float specStrength;
uniform float4 glowColor;
uniform float isLightMode;

float sdLensBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    half4 base = content.eval(coord);
    if (lensRect.z <= 1.0 || lensRect.w <= 1.0) {
        return base;
    }

    float r = clamp(cornerRadius, 1.0, min(lensRect.z, lensRect.w));
    float d = sdLensBox(coord - lensRect.xy, lensRect.zw, r);

    // Subtle elevation halo just outside the lifted active lens (premultiplied SrcOver)
    if (d > 0.0) {
        float halo = clamp(1.0 - d / (5.5 * density), 0.0, 1.0) * liftAmount;
        half haloA = half(halo * 0.16 * glowColor.a);
        half3 haloPremul = half3(glowColor.rgb) * haloA;
        half3 outRgb = haloPremul + base.rgb * (half(1.0) - haloA);
        half outAlpha = haloA + base.a * (half(1.0) - haloA);
        return half4(clamp(outRgb, half3(0.0), half3(outAlpha)), clamp(outAlpha, half(0.0), half(1.0)));
    }

    float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
    float2 n = float2(
        sdLensBox(coord + float2(1.0, 0.0) - lensRect.xy, lensRect.zw, r) -
            sdLensBox(coord - float2(1.0, 0.0) - lensRect.xy, lensRect.zw, r),
        sdLensBox(coord + float2(0.0, 1.0) - lensRect.xy, lensRect.zw, r) -
            sdLensBox(coord - float2(0.0, 1.0) - lensRect.xy, lensRect.zw, r)
    );
    float nLen = length(n);
    n = nLen > 0.0001 ? n / nLen : float2(0.0, -1.0);

    float shortSide = min(lensRect.z, lensRect.w) * 2.0;
    float bevel = clamp(shortSide * (0.28 + 0.16 * liftAmount), 8.0 * density, 26.0 * density);
    float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
    float slope = (pow(1.0 + 4.0 * t, -2.0) - 0.04) / 0.96;

    // Convex water-droplet magnification + gravitational rim warp
    float2 rel = coord - lensRect.xy;
    float magStrength = 0.22 + 0.78 * liftAmount;
    float magFactor = 1.0 - (0.115 * magStrength * (0.35 + 0.65 * t));
    float2 magCoord = lensRect.xy + rel * magFactor;
    float refr = min(shortSide * 0.32, bevel * 0.28) * clamp(refractionStrength, 0.0, 1.5) * (0.32 + 0.92 * liftAmount);
    float2 offset = n * (-slope * refr);

    // iOS 27 RGB chromatic dispersion along the curved water droplet edge
    float disp = (0.20 + 0.32 * liftAmount) * clamp(refractionStrength, 0.0, 1.5);
    float2 lo = float2(1.0, 1.0);
    float2 hi = max(resolution - float2(1.0, 1.0), lo);
    float2 cR = clamp(magCoord + offset * (1.0 - disp * slope), lo, hi);
    float2 cG = clamp(magCoord + offset, lo, hi);
    float2 cB = clamp(magCoord + offset * (1.0 + disp * slope), lo, hi);

    half4 sR = content.eval(cR);
    half4 sG = content.eval(cG);
    half4 sB = content.eval(cB);
    half3 refracted = half3(
        sR.a > half(0.001) ? clamp(sR.r / sR.a, half(0.0), half(1.0)) : half(0.0),
        sG.a > half(0.001) ? clamp(sG.g / sG.a, half(0.0), half(1.0)) : half(0.0),
        sB.a > half(0.001) ? clamp(sB.b / sB.a, half(0.0), half(1.0)) : half(0.0)
    );
    half alpha = max(max(sR.a, sG.a), sB.a);

    // True water droplet brightness & vibrancy inside the lens
    float lumR = dot(float3(refracted), float3(0.2126, 0.7152, 0.0722));
    refracted = clamp(mix(half3(half(lumR)), refracted, half(1.18 + 0.16 * liftAmount)) * half(1.05 + 0.07 * liftAmount), half3(0.0), half3(1.0));

    // Directional optical specular rim (top + bottom crescent + travel-shifted sheen)
    float2 lightDir = normalize(float2(-0.45 - 0.35 * travelSpeed, -0.85));
    float facing = dot(n, -lightDir);
    float lobeF = pow(max(facing, 0.0), 3.6);
    float lobeB = pow(max(-facing, 0.0), 3.6);
    float hair = clamp(1.0 - abs(d + 1.0 * density) / (2.0 * density), 0.0, 1.0) * cov;
    float innerRim = clamp(1.0 - (-d) / (4.2 * density), 0.0, 1.0) * cov;
    float effSpec = max(specStrength, 0.42);
    float spec = (hair * (0.28 + 0.78 * (lobeF + lobeB * 0.85)) + innerRim * 0.20 * lobeF) *
        effSpec * (0.48 + 0.52 * liftAmount);

    // Top-center convex water dome specular highlight
    float2 domeDelta = float2(rel.x / max(lensRect.z, 1.0), (rel.y + lensRect.w * 0.48) / max(lensRect.w * 0.72, 1.0));
    float dome = exp(-dot(domeDelta, domeDelta) * 2.6) * (0.08 + 0.16 * liftAmount) * cov;

    // Chromatic lens rim matching iOS 27 preview: blue left, pink right, mint bottom, white top
    half3 sidePrism = mix(half3(0.275, 0.627, 1.0), half3(1.0, 0.314, 0.510), clamp(0.5 + 0.5 * n.x, 0.0, 1.0));
    half3 vertPrism = mix(half3(1.0, 1.0, 1.0), half3(0.431, 1.0, 0.745), clamp(0.5 + 0.5 * n.y, 0.0, 1.0));
    half3 prismTint = mix(sidePrism, vertPrism, abs(n.y));
    half3 rimColor = mix(half3(1.0), prismTint, half((0.28 + 0.52 * liftAmount) * max(refractionStrength, 0.65)));

    // Water droplet body tint + dome sheen
    half bodyBoost = half((0.05 + 0.07 * liftAmount) * (1.0 - 0.35 * t));
    half3 glassBody = mix(refracted, isLightMode > 0.5 ? half3(1.0) : half3(0.88, 0.94, 1.0), bodyBoost);
    half3 finalRgb = clamp(glassBody + half3(half(dome)) + rimColor * half(spec), half3(0.0), half3(1.0));
    half outA = max(alpha, half(clamp(cov * (0.14 + 0.14 * liftAmount) + spec + dome, 0.0, 1.0)));

    return half4(finalRgb * outA, outA);
}
"""
