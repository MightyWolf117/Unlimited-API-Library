package com.unlimited.client.model.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.unlimited.Unlimited;
import com.unlimited.client.model.player.ItemInteractionPosePresets;
import com.unlimited.client.texture.ComplexTextureSpec;
import com.unlimited.client.texture.TextureAnimationEffect;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.io.Reader;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses creator-delivered data-driven pseudo-3D item asset JSON files located under
 * {@code assets/<namespace>/unlimited/items/<path>.json} into {@link Pseudo3dModelDefinition}
 * instances that are automatically normalized and fitted by {@link ItemAutoFitter}.
 */
public final class ModernItemJsonLoader {

    private static final Gson GSON = new GsonBuilder().create();

    private ModernItemJsonLoader() {
    }

    /**
     * Parses a model definition JSON document from {@code reader}.
     *
     * @param id     canonical model definition identifier
     * @param reader UTF-8 JSON reader
     * @return parsed {@link Pseudo3dModelDefinition}
     */
    public static Pseudo3dModelDefinition parse(Identifier id, Reader reader) {
        JsonObject root = GSON.fromJson(reader, JsonObject.class);
        if (root == null) {
            throw new IllegalArgumentException("Empty JSON model definition for " + id);
        }

        Pseudo3dModelDefinition.Builder builder = Pseudo3dModelDefinition.builder(id);

        if (root.has("archetype")) {
            String arch = root.get("archetype").getAsString().toUpperCase(Locale.ROOT);
            builder.archetype(Pseudo3dModelDefinition.Archetype.valueOf(arch));
        }
        if (root.has("playerPose")) {
            String poseName = root.get("playerPose").getAsString().toUpperCase(Locale.ROOT);
            builder.playerPosePreset(ItemInteractionPosePresets.Preset.valueOf(poseName));
        }
        if (root.has("preferredSpan")) {
            builder.preferredSpan(root.get("preferredSpan").getAsFloat());
        }
        if (root.has("enableFirstPersonSway")) {
            builder.enableFirstPersonSway(root.get("enableFirstPersonSway").getAsBoolean());
        }
        if (root.has("autoFitDisplayPoses")) {
            builder.autoFitDisplayPoses(root.get("autoFitDisplayPoses").getAsBoolean());
        }
        if (root.has("gripAnchor")) {
            Vector3f grip = readVec3(root.get("gripAnchor"), new Vector3f());
            builder.gripAnchor(grip.x(), grip.y(), grip.z());
        }

        if (root.has("textures") && root.get("textures").isJsonObject()) {
            JsonObject texObj = root.getAsJsonObject("textures");
            for (Map.Entry<String, JsonElement> entry : texObj.entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    builder.putTextureSlot(
                            entry.getKey(),
                            parseTextureSpec(id, entry.getKey(), entry.getValue().getAsJsonObject())
                    );
                }
            }
        }

        if (root.has("displayOverrides") && root.get("displayOverrides").isJsonObject()) {
            JsonObject dispObj = root.getAsJsonObject("displayOverrides");
            for (Map.Entry<String, JsonElement> entry : dispObj.entrySet()) {
                ItemDisplayContext ctx = parseDisplayContext(entry.getKey());
                if (ctx != null && entry.getValue().isJsonObject()) {
                    JsonObject o = entry.getValue().getAsJsonObject();
                    Vector3f rot = readVec3(o.get("rotation"), new Vector3f());
                    Vector3f trans = readVec3(o.get("translation"), new Vector3f());
                    Vector3f scale = readVec3(o.get("scale"), new Vector3f(1.0F, 1.0F, 1.0F));
                    builder.overrideDisplayPose(ctx, new DisplayPose(rot, trans, scale));
                }
            }
        }

        if (root.has("parts") && root.get("parts").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("parts")) {
                if (elem.isJsonObject()) {
                    builder.addPart(parsePart(elem.getAsJsonObject()));
                }
            }
        }

        return builder.build();
    }

    private static ComplexTextureSpec parseTextureSpec(Identifier modelId, String slotName, JsonObject obj) {
        Identifier texId = Identifier.fromNamespaceAndPath(
                modelId.getNamespace(),
                modelId.getPath() + "_" + slotName.toLowerCase(Locale.ROOT)
        );
        ComplexTextureSpec.Builder tb = ComplexTextureSpec.builder(texId);
        int w = obj.has("width") ? obj.get("width").getAsInt() : 64;
        int h = obj.has("height") ? obj.get("height").getAsInt() : 64;
        tb.resolution(w, h);
        if (obj.has("baseTexture")) {
            tb.baseTexture(Identifier.parse(obj.get("baseTexture").getAsString()));
        }
        if (obj.has("maskTexture")) {
            tb.maskTexture(Identifier.parse(obj.get("maskTexture").getAsString()));
        }
        if (obj.has("targetFps")) {
            tb.targetFps(obj.get("targetFps").getAsFloat());
        }
        if (obj.has("proceduralTop") || obj.has("proceduralBottom")) {
            int top = obj.has("proceduralTop") ? parseColor(obj.get("proceduralTop"), 0xFF334155) : 0xFF334155;
            int bot = obj.has("proceduralBottom") ? parseColor(obj.get("proceduralBottom"), 0xFF141B29) : 0xFF141B29;
            tb.proceduralBaseColors(top, bot);
        }
        if (obj.has("effects") && obj.get("effects").isJsonArray()) {
            for (JsonElement e : obj.getAsJsonArray("effects")) {
                if (e.isJsonObject()) {
                    JsonObject eo = e.getAsJsonObject();
                    TextureAnimationEffect.EffectSpec spec = new TextureAnimationEffect.EffectSpec();
                    if (eo.has("type")) spec.type = eo.get("type").getAsString();
                    if (eo.has("axis")) spec.axis = eo.get("axis").getAsString();
                    if (eo.has("speed")) spec.speed = eo.get("speed").getAsFloat();
                    if (eo.has("frequency")) spec.frequency = eo.get("frequency").getAsFloat();
                    if (eo.has("intensity")) spec.intensity = eo.get("intensity").getAsFloat();
                    if (eo.has("threshold")) spec.threshold = eo.get("threshold").getAsFloat();
                    if (eo.has("useMask")) spec.useMask = eo.get("useMask").getAsBoolean();
                    if (eo.has("minU")) spec.minU = eo.get("minU").getAsFloat();
                    if (eo.has("minV")) spec.minV = eo.get("minV").getAsFloat();
                    if (eo.has("maxU")) spec.maxU = eo.get("maxU").getAsFloat();
                    if (eo.has("maxV")) spec.maxV = eo.get("maxV").getAsFloat();
                    if (eo.has("color")) spec.colorArgb = parseColor(eo.get("color"), 0);
                    tb.addEffect(spec.compile());
                }
            }
        }
        return tb.build();
    }

    private static Pseudo3dPart parsePart(JsonObject obj) {
        String id = obj.has("id") ? obj.get("id").getAsString() : "part";
        Pseudo3dPart.Builder pb = Pseudo3dPart.builder(id);

        if (obj.has("pivot")) {
            Vector3f p = readVec3(obj.get("pivot"), new Vector3f());
            pb.pivot(p.x(), p.y(), p.z());
        }
        if (obj.has("rotation")) {
            Vector3f r = readVec3(obj.get("rotation"), new Vector3f());
            pb.rotation(r.x(), r.y(), r.z());
        }
        if (obj.has("translation")) {
            Vector3f t = readVec3(obj.get("translation"), new Vector3f());
            pb.translation(t.x(), t.y(), t.z());
        }
        if (obj.has("scale")) {
            Vector3f s = readVec3(obj.get("scale"), new Vector3f(1.0F, 1.0F, 1.0F));
            pb.scale(s.x(), s.y(), s.z());
        }
        if (obj.has("material")) {
            pb.material(Pseudo3dMaterialMode.valueOf(obj.get("material").getAsString().toUpperCase(Locale.ROOT)));
        }
        if (obj.has("textureSlot")) {
            pb.textureSlot(obj.get("textureSlot").getAsString());
        }
        if (obj.has("tint")) {
            pb.tint(parseColor(obj.get("tint"), 0xFFFFFFFF));
        }
        if (obj.has("includeInAutoFit")) {
            pb.includeInAutoFit(obj.get("includeInAutoFit").getAsBoolean());
        }

        if (obj.has("shapes") && obj.get("shapes").isJsonArray()) {
            for (JsonElement s : obj.getAsJsonArray("shapes")) {
                if (s.isJsonObject()) {
                    pb.addShape(parseShape(s.getAsJsonObject()));
                }
            }
        }
        if (obj.has("animations") && obj.get("animations").isJsonArray()) {
            for (JsonElement a : obj.getAsJsonArray("animations")) {
                if (a.isJsonObject()) {
                    pb.addAnimation(parseAnimation(a.getAsJsonObject()));
                }
            }
        }
        if (obj.has("surfaces") && obj.get("surfaces").isJsonArray()) {
            for (JsonElement surf : obj.getAsJsonArray("surfaces")) {
                if (surf.isJsonObject()) {
                    pb.addSurface(parseSurface(surf.getAsJsonObject()));
                }
            }
        }
        if (obj.has("children") && obj.get("children").isJsonArray()) {
            for (JsonElement child : obj.getAsJsonArray("children")) {
                if (child.isJsonObject()) {
                    pb.addChild(parsePart(child.getAsJsonObject()));
                }
            }
        }
        return pb.build();
    }

    private static Pseudo3dShape parseShape(JsonObject obj) {
        String type = obj.has("type") ? obj.get("type").getAsString().toLowerCase(Locale.ROOT) : "box";
        float[] uv = readUv(obj.get("uv"));
        float u0 = uv[0], v0 = uv[1], u1 = uv[2], v1 = uv[3];

        return switch (type) {
            case "tapered_prism", "prism" -> {
                Vector3f from = readVec3(obj.get("from"), new Vector3f());
                Vector3f to = readVec3(obj.get("to"), new Vector3f(1.0F, 1.0F, 1.0F));
                float insetX = obj.has("topInsetX") ? obj.get("topInsetX").getAsFloat() : 0.0F;
                float insetZ = obj.has("topInsetZ") ? obj.get("topInsetZ").getAsFloat() : 0.0F;
                float shiftX = obj.has("topShiftX") ? obj.get("topShiftX").getAsFloat() : 0.0F;
                float shiftZ = obj.has("topShiftZ") ? obj.get("topShiftZ").getAsFloat() : 0.0F;
                yield Pseudo3dShape.taperedPrism(
                        from.x(), from.y(), from.z(), to.x(), to.y(), to.z(),
                        insetX, insetZ, shiftX, shiftZ, u0, v0, u1, v1
                );
            }
            case "chamfered_box", "chamfer" -> {
                Vector3f from = readVec3(obj.get("from"), new Vector3f());
                Vector3f to = readVec3(obj.get("to"), new Vector3f(1.0F, 1.0F, 1.0F));
                float bevel = obj.has("bevel") ? obj.get("bevel").getAsFloat() : 0.25F;
                yield Pseudo3dShape.chamferedBox(
                        from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), bevel, u0, v0, u1, v1
                );
            }
            case "cylinder" -> {
                Vector3f center = readVec3(obj.get("center"), new Vector3f());
                float radius = obj.has("radius") ? obj.get("radius").getAsFloat() : 0.5F;
                float length = obj.has("length") ? obj.get("length").getAsFloat() : 2.0F;
                int sides = obj.has("sides") ? obj.get("sides").getAsInt() : 10;
                Pseudo3dShape.AxisDirection axis = obj.has("axis")
                        ? Pseudo3dShape.AxisDirection.valueOf(obj.get("axis").getAsString().toUpperCase(Locale.ROOT))
                        : Pseudo3dShape.AxisDirection.Z;
                yield Pseudo3dShape.cylinder(center.x(), center.y(), center.z(), radius, length, sides, axis, u0, v0, u1, v1);
            }
            case "quad_panel", "quad" -> {
                Vector3f p0 = readVec3(obj.get("p0"), new Vector3f(-0.5F, -0.5F, 0.0F));
                Vector3f p1 = readVec3(obj.get("p1"), new Vector3f(0.5F, -0.5F, 0.0F));
                Vector3f p2 = readVec3(obj.get("p2"), new Vector3f(0.5F, 0.5F, 0.0F));
                Vector3f p3 = readVec3(obj.get("p3"), new Vector3f(-0.5F, 0.5F, 0.0F));
                boolean ds = obj.has("doubleSided") && obj.get("doubleSided").getAsBoolean();
                yield Pseudo3dShape.quadPanel(p0, p1, p2, p3, u0, v0, u1, v1, ds);
            }
            default -> {
                Vector3f from = readVec3(obj.get("from"), new Vector3f());
                Vector3f to = readVec3(obj.get("to"), new Vector3f(1.0F, 1.0F, 1.0F));
                yield Pseudo3dShape.box(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), u0, v0, u1, v1);
            }
        };
    }

    private static Pseudo3dAnimationChannel parseAnimation(JsonObject obj) {
        Pseudo3dAnimationChannel.Driver driver = Pseudo3dAnimationChannel.Driver.valueOf(
                obj.get("driver").getAsString().toUpperCase(Locale.ROOT)
        );
        Pseudo3dAnimationChannel.Target target = Pseudo3dAnimationChannel.Target.valueOf(
                obj.get("target").getAsString().toUpperCase(Locale.ROOT)
        );
        float amp = obj.has("amplitude") ? obj.get("amplitude").getAsFloat() : 1.0F;
        float offset = obj.has("offset") ? obj.get("offset").getAsFloat() : 0.0F;
        float freq = obj.has("frequency") ? obj.get("frequency").getAsFloat() : 1.0F;
        float phase = obj.has("phase") ? obj.get("phase").getAsFloat() : 0.0F;
        float vMin = obj.has("visibilityMin") ? obj.get("visibilityMin").getAsFloat() : 0.0F;
        float vMax = obj.has("visibilityMax") ? obj.get("visibilityMax").getAsFloat() : 1.0F;
        return new Pseudo3dAnimationChannel(driver, target, amp, offset, freq, phase, vMin, vMax);
    }

    private static DiegeticSurfaceSpec parseSurface(JsonObject obj) {
        String id = obj.has("surfaceId") ? obj.get("surfaceId").getAsString() : "screen";
        DiegeticSurfaceSpec.Builder b = DiegeticSurfaceSpec.builder(id);
        if (obj.has("center")) {
            Vector3f c = readVec3(obj.get("center"), new Vector3f());
            b.center(c.x(), c.y(), c.z());
        }
        if (obj.has("rotation")) {
            Vector3f r = readVec3(obj.get("rotation"), new Vector3f());
            b.rotation(r.x(), r.y(), r.z());
        }
        float w = obj.has("width") ? obj.get("width").getAsFloat() : 2.6F;
        float h = obj.has("height") ? obj.get("height").getAsFloat() : 1.9F;
        b.size(w, h);
        if (obj.has("bezelThickness")) {
            b.bezelThickness(obj.get("bezelThickness").getAsFloat());
        }
        int bezel = obj.has("bezelColor") ? parseColor(obj.get("bezelColor"), 0xFF0F172A) : 0xFF0F172A;
        int bgTop = obj.has("bgTopColor") ? parseColor(obj.get("bgTopColor"), 0xE80A2540) : 0xE80A2540;
        int bgBot = obj.has("bgBottomColor") ? parseColor(obj.get("bgBottomColor"), 0xE804101F) : 0xE804101F;
        int accent = obj.has("accentColor") ? parseColor(obj.get("accentColor"), 0xFF38BDF8) : 0xFF38BDF8;
        b.colors(bezel, bgTop, bgBot, accent);
        if (obj.has("defaultLabel")) {
            b.defaultLabel(obj.get("defaultLabel").getAsString());
        }
        return b.build();
    }

    private static Vector3f readVec3(@Nullable JsonElement el, Vector3f fallback) {
        if (el == null || !el.isJsonArray()) {
            return fallback;
        }
        List<JsonElement> arr = el.getAsJsonArray().asList();
        if (arr.size() < 3) {
            return fallback;
        }
        return new Vector3f(arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
    }

    private static float[] readUv(@Nullable JsonElement el) {
        if (el != null && el.isJsonArray()) {
            List<JsonElement> arr = el.getAsJsonArray().asList();
            if (arr.size() >= 4) {
                return new float[] {
                        arr.get(0).getAsFloat(),
                        arr.get(1).getAsFloat(),
                        arr.get(2).getAsFloat(),
                        arr.get(3).getAsFloat()
                };
            }
        }
        return new float[] {0.0F, 0.0F, 1.0F, 1.0F};
    }

    private static int parseColor(@Nullable JsonElement el, int fallback) {
        if (el == null || el.isJsonNull()) {
            return fallback;
        }
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            return el.getAsInt();
        }
        String raw = el.getAsString().trim();
        try {
            if (raw.startsWith("#")) {
                raw = raw.substring(1);
            } else if (raw.startsWith("0x") || raw.startsWith("0X")) {
                raw = raw.substring(2);
            }
            long parsed = Long.parseLong(raw, 16);
            if (raw.length() <= 6) {
                parsed |= 0xFF000000L;
            }
            return (int) parsed;
        } catch (NumberFormatException ex) {
            Unlimited.LOGGER.warn("Invalid ARGB color literal '{}'", raw);
            return fallback;
        }
    }

    private static @Nullable ItemDisplayContext parseDisplayContext(String name) {
        String norm = name.trim().toLowerCase(Locale.ROOT);
        for (ItemDisplayContext ctx : ItemDisplayContext.values()) {
            if (ctx.getSerializedName().equals(norm)) {
                return ctx;
            }
        }
        return null;
    }
}
