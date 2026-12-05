package dev.azzurone.beaconskybreak;

/**
 * Runtime source patch for the BSL 10 cloud library.
 *
 * Iris supplies the fully-expanded shader source to its ProgramSet. This patch
 * changes only BSL programs that contain the known cloud-rendering functions;
 * other shader packs and unrelated BSL programs are returned untouched.
 */
public final class BeaconSkybreakShaderPatch {
    private static final String UNIFORMS_AND_MASK = """
            uniform vec4 skybreakBeaconData[32];
            uniform int skybreakBeaconCount;

            float SkybreakBeaconCloudDensity(vec3 sampleWorldPos, vec3 cameraWorldPos) {
                float densityMask = 1.0;
                vec2 sampleRelative = sampleWorldPos.xz - cameraWorldPos.xz;

                for (int i = 0; i < 32; i++) {
                    if (i >= skybreakBeaconCount) break;

                    vec4 beacon = skybreakBeaconData[i];
                    vec2 delta = sampleRelative - beacon.xz;
                    float verticalDistance = max(sampleWorldPos.y - (cameraWorldPos.y + beacon.y), 0.0);
                    float radius = min(192.0, 80.0 + verticalDistance * 0.18);
                    float feather = clamp(radius * 0.075, 10.0, 18.0);
                    float outsideOpening = smoothstep(radius - feather, radius + feather, length(delta));

                    densityMask = min(densityMask, outsideOpening);
                }

                return densityMask;
            }
            """;

    private static final String SKYBOX_SAMPLE =
            "float noise = CloudSample(cloudCoord, wind, currentStep, sunCoverage, dither);";
    private static final String VOLUMETRIC_SAMPLE =
            "noise *= step(lowerY, samplePos.y) * step(samplePos.y, upperY);";

    private BeaconSkybreakShaderPatch() {}

    public static String patch(String source) {
        if (source == null
                || !source.contains("vec4 DrawCloudVolumetric(")
                || !source.contains("vec4 DrawCloudSkybox(")
                || !source.contains(SKYBOX_SAMPLE)
                || !source.contains(VOLUMETRIC_SAMPLE)
                || source.contains("SkybreakBeaconCloudDensity(")) {
            return source;
        }

        int overworld = source.indexOf("#ifdef OVERWORLD");
        if (overworld < 0) return source;

        int insertion = overworld + "#ifdef OVERWORLD".length();
        String patched = source.substring(0, insertion) + "\n\n" + UNIFORMS_AND_MASK
                + source.substring(insertion);

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(SKYBOX_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        SKYBOX_SAMPLE + "\n\t\t\tnoise *= SkybreakBeaconCloudDensity(cameraPosition + planeCoord, cameraPosition);"));

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(VOLUMETRIC_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        VOLUMETRIC_SAMPLE + "\n\t\tnoise *= SkybreakBeaconCloudDensity(samplePos, cameraPos);"));

        if (patched.equals(source)) return source;
        return patched;
    }
}
