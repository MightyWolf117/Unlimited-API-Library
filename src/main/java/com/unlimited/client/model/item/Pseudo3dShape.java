package com.unlimited.client.model.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Precomputed pseudo-3D polygon primitive built from oriented textured quads with
 * automatically verified outward normals and normalized UV coordinates.
 * <p>
 * Supports standard boxes, sloped/tapered shooter housings ({@link #taperedPrism}),
 * beveled octagonal/polyhedral receivers ({@link #chamferedBox}), multi-sided barrels
 * ({@link #cylinder}), and tilted 3D plates ({@link #quadPanel}).
 */
public final class Pseudo3dShape {

    /**
     * Axis direction for cylindrical barrel/optic primitives.
     */
    public enum AxisDirection {
        /** X extrusion axis. */
        X,
        /** Y extrusion axis. */
        Y,
        /** Z extrusion axis. */
        Z
    }

    /**
     * Single CCW-wound textured quad with precomputed unit outward normal.
     *
     * @param p0     bottom-left vertex
     * @param u0     vertex 0 U
     * @param v0     vertex 0 V
     * @param p1     bottom-right vertex
     * @param u1     vertex 1 U
     * @param v1     vertex 1 V
     * @param p2     top-right vertex
     * @param u2     vertex 2 U
     * @param v2     vertex 2 V
     * @param p3     top-left vertex
     * @param u3     vertex 3 U
     * @param v3     vertex 3 V
     * @param normal unit outward surface normal
     */
    public record QuadFace(
            Vector3f p0, float u0, float v0,
            Vector3f p1, float u1, float v1,
            Vector3f p2, float u2, float v2,
            Vector3f p3, float u3, float v3,
            Vector3f normal
    ) {
        /**
         * Emits this quad into a {@link VertexConsumer} using {@code DefaultVertexFormat.ENTITY}.
         *
         * @param pose          current pose matrix &amp; normal matrix
         * @param consumer      target vertex consumer
         * @param tintArgb      ARGB color multiplier
         * @param packedOverlay packed overlay coordinates
         * @param packedLight   packed lightmap coordinates
         */
        public void emit(
                PoseStack.Pose pose,
                VertexConsumer consumer,
                int tintArgb,
                int packedOverlay,
                int packedLight
        ) {
            Matrix4f mat = pose.pose();
            Vector3f transformedNormal = pose.transformNormal(this.normal, new Vector3f());
            float nx = transformedNormal.x();
            float ny = transformedNormal.y();
            float nz = transformedNormal.z();

            consumer.addVertex(mat, this.p0.x(), this.p0.y(), this.p0.z())
                    .setColor(tintArgb).setUv(this.u0, this.v0).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
            consumer.addVertex(mat, this.p1.x(), this.p1.y(), this.p1.z())
                    .setColor(tintArgb).setUv(this.u1, this.v1).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
            consumer.addVertex(mat, this.p2.x(), this.p2.y(), this.p2.z())
                    .setColor(tintArgb).setUv(this.u2, this.v2).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
            consumer.addVertex(mat, this.p3.x(), this.p3.y(), this.p3.z())
                    .setColor(tintArgb).setUv(this.u3, this.v3).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
        }
    }

    private final List<QuadFace> faces;

    private Pseudo3dShape(List<QuadFace> faces) {
        this.faces = Collections.unmodifiableList(faces);
    }

    /**
     * Returns immutable list of quads forming this shape.
     *
     * @return quad face list
     */
    public List<QuadFace> faces() {
        return this.faces;
    }

    /**
     * Emits all quads of this shape into {@code consumer}.
     *
     * @param pose          current pose
     * @param consumer      target vertex consumer
     * @param tintArgb      ARGB color multiplier
     * @param packedOverlay packed overlay UV1
     * @param packedLight   packed light UV2
     */
    public void emit(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            int tintArgb,
            int packedOverlay,
            int packedLight
    ) {
        for (int i = 0; i < this.faces.size(); i++) {
            this.faces.get(i).emit(pose, consumer, tintArgb, packedOverlay, packedLight);
        }
    }

    /**
     * Visits all vertex positions in model-part local coordinates (used by auto-fitting &amp; GUI extents).
     *
     * @param visitor vertex coordinate sink
     */
    public void visitVertices(Consumer<Vector3f> visitor) {
        for (int i = 0; i < this.faces.size(); i++) {
            QuadFace f = this.faces.get(i);
            visitor.accept(f.p0());
            visitor.accept(f.p1());
            visitor.accept(f.p2());
            visitor.accept(f.p3());
        }
    }

    // =========================================================================
    // Primitive Factories
    // =========================================================================

    /**
     * Creates an axis-aligned 3D cuboid spanning {@code [min..max]}.
     *
     * @param minX minimum X
     * @param minY minimum Y
     * @param minZ minimum Z
     * @param maxX maximum X
     * @param maxY maximum Y
     * @param maxZ maximum Z
     * @param u0   left U
     * @param v0   top V
     * @param u1   right U
     * @param v1   bottom V
     * @return cuboid shape
     */
    public static Pseudo3dShape box(
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            float u0, float v0, float u1, float v1
    ) {
        return taperedPrism(minX, minY, minZ, maxX, maxY, maxZ, 0.0F, 0.0F, 0.0F, 0.0F, u0, v0, u1, v1);
    }

    /**
     * Creates a trapezoidal / sloped 3D prism whose top face can taper inward along X/Z and
     * shift along X/Z (ideal for slanted shooter shrouds, pistol grips, and angled magazines).
     *
     * @param minX      bottom min X
     * @param minY      bottom Y
     * @param minZ      bottom min Z
     * @param maxX      bottom max X
     * @param maxY      top Y
     * @param maxZ      bottom max Z
     * @param topInsetX X inset on top face
     * @param topInsetZ Z inset on top face
     * @param topShiftX X shift on top face
     * @param topShiftZ Z shift on top face
     * @param u0        left U
     * @param v0        top V
     * @param u1        right U
     * @param v1        bottom V
     * @return tapered prism shape
     */
    public static Pseudo3dShape taperedPrism(
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            float topInsetX, float topInsetZ,
            float topShiftX, float topShiftZ,
            float u0, float v0, float u1, float v1
    ) {
        Vector3f b00 = new Vector3f(minX, minY, minZ);
        Vector3f b10 = new Vector3f(maxX, minY, minZ);
        Vector3f b11 = new Vector3f(maxX, minY, maxZ);
        Vector3f b01 = new Vector3f(minX, minY, maxZ);

        float tMinX = minX + topInsetX + topShiftX;
        float tMaxX = maxX - topInsetX + topShiftX;
        float tMinZ = minZ + topInsetZ + topShiftZ;
        float tMaxZ = maxZ - topInsetZ + topShiftZ;

        Vector3f t00 = new Vector3f(tMinX, maxY, tMinZ);
        Vector3f t10 = new Vector3f(tMaxX, maxY, tMinZ);
        Vector3f t11 = new Vector3f(tMaxX, maxY, tMaxZ);
        Vector3f t01 = new Vector3f(tMinX, maxY, tMaxZ);

        Vector3f center = new Vector3f(
                (minX + maxX + tMinX + tMaxX) * 0.25F,
                (minY + maxY) * 0.5F,
                (minZ + maxZ + tMinZ + tMaxZ) * 0.25F
        );

        List<QuadFace> list = new ArrayList<>(6);
        list.add(orientedQuad(b01, b11, t11, t01, u0, v0, u1, v1, center)); // +Z
        list.add(orientedQuad(b10, b00, t00, t10, u0, v0, u1, v1, center)); // -Z
        list.add(orientedQuad(b11, b10, t10, t11, u0, v0, u1, v1, center)); // +X
        list.add(orientedQuad(b00, b01, t01, t00, u0, v0, u1, v1, center)); // -X
        list.add(orientedQuad(t01, t11, t10, t00, u0, v0, u1, v1, center)); // +Y (top)
        list.add(orientedQuad(b00, b10, b11, b01, u0, v0, u1, v1, center)); // -Y (bottom)
        return new Pseudo3dShape(list);
    }

    /**
     * Creates a beveled octagonal-profile housing extruded along {@code Z}, removing sharp box corners.
     *
     * @param minX  minimum X
     * @param minY  minimum Y
     * @param minZ  minimum Z
     * @param maxX  maximum X
     * @param maxY  maximum Y
     * @param maxZ  maximum Z
     * @param bevel edge chamfer size
     * @param u0    left U
     * @param v0    top V
     * @param u1    right U
     * @param v1    bottom V
     * @return chamfered shape
     */
    public static Pseudo3dShape chamferedBox(
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            float bevel,
            float u0, float v0, float u1, float v1
    ) {
        float w = maxX - minX;
        float h = maxY - minY;
        float b = Math.clamp(bevel, 0.0F, Math.min(Math.abs(w), Math.abs(h)) * 0.42F);
        if (b <= 1.0E-4F) {
            return box(minX, minY, minZ, maxX, maxY, maxZ, u0, v0, u1, v1);
        }

        // 8-point octagonal cross-section in XY
        float[] px = {minX + b, maxX - b, maxX, maxX, maxX - b, minX + b, minX, minX};
        float[] py = {minY, minY, minY + b, maxY - b, maxY, maxY, maxY - b, minY + b};
        Vector3f center = new Vector3f((minX + maxX) * 0.5F, (minY + maxY) * 0.5F, (minZ + maxZ) * 0.5F);

        List<QuadFace> list = new ArrayList<>(12);
        for (int i = 0; i < 8; i++) {
            int j = (i + 1) % 8;
            Vector3f a0 = new Vector3f(px[i], py[i], minZ);
            Vector3f b0 = new Vector3f(px[j], py[j], minZ);
            Vector3f b1 = new Vector3f(px[j], py[j], maxZ);
            Vector3f a1 = new Vector3f(px[i], py[i], maxZ);
            list.add(orientedQuad(a0, b0, b1, a1, u0, v0, u1, v1, center));
        }

        // Front (+Z) and back (-Z) octagon caps split cleanly into 3 quads each
        Vector3f fCenter = new Vector3f(center.x(), center.y(), maxZ);
        Vector3f rCenter = new Vector3f(center.x(), center.y(), minZ);
        for (int i = 0; i < 8; i += 2) {
            int i1 = (i + 1) % 8;
            int i2 = (i + 2) % 8;
            list.add(orientedQuad(
                    fCenter,
                    new Vector3f(px[i], py[i], maxZ),
                    new Vector3f(px[i1], py[i1], maxZ),
                    new Vector3f(px[i2], py[i2], maxZ),
                    u0, v0, u1, v1, center
            ));
            list.add(orientedQuad(
                    rCenter,
                    new Vector3f(px[i2], py[i2], minZ),
                    new Vector3f(px[i1], py[i1], minZ),
                    new Vector3f(px[i], py[i], minZ),
                    u0, v0, u1, v1, center
            ));
        }
        return new Pseudo3dShape(list);
    }

    /**
     * Creates an N-sided cylindrical prism along {@code axis}, suitable for rifle barrels,
     * muzzle brakes, cylindrical scopes, and rotary magazines.
     *
     * @param cx     center X
     * @param cy     center Y
     * @param cz     center Z
     * @param radius cylinder radius
     * @param length cylinder length
     * @param sides  polygon sides ({@code [4..24]})
     * @param axis   extrusion axis
     * @param u0     left U
     * @param v0     top V
     * @param u1     right U
     * @param v1     bottom V
     * @return cylindrical prism shape
     */
    public static Pseudo3dShape cylinder(
            float cx, float cy, float cz,
            float radius, float length, int sides,
            AxisDirection axis,
            float u0, float v0, float u1, float v1
    ) {
        int n = Math.clamp(sides, 4, 24);
        float halfLen = length * 0.5F;
        Vector3f center = new Vector3f(cx, cy, cz);
        List<QuadFace> list = new ArrayList<>(n * 2);

        Vector3f[] ringA = new Vector3f[n];
        Vector3f[] ringB = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            float angle = (float) (2.0D * Math.PI * i / n);
            float c = Mth.cos(angle) * radius;
            float s = Mth.sin(angle) * radius;
            ringA[i] = switch (axis) {
                case X -> new Vector3f(cx - halfLen, cy + c, cz + s);
                case Y -> new Vector3f(cx + c, cy - halfLen, cz + s);
                case Z -> new Vector3f(cx + c, cy + s, cz - halfLen);
            };
            ringB[i] = switch (axis) {
                case X -> new Vector3f(cx + halfLen, cy + c, cz + s);
                case Y -> new Vector3f(cx + c, cy + halfLen, cz + s);
                case Z -> new Vector3f(cx + c, cy + s, cz + halfLen);
            };
        }

        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float su0 = Mth.lerp((float) i / n, u0, u1);
            float su1 = Mth.lerp((float) (i + 1) / n, u0, u1);
            list.add(orientedQuad(ringA[i], ringA[j], ringB[j], ringB[i], su0, v0, su1, v1, center));
        }

        Vector3f capA = switch (axis) {
            case X -> new Vector3f(cx - halfLen, cy, cz);
            case Y -> new Vector3f(cx, cy - halfLen, cz);
            case Z -> new Vector3f(cx, cy, cz - halfLen);
        };
        Vector3f capB = switch (axis) {
            case X -> new Vector3f(cx + halfLen, cy, cz);
            case Y -> new Vector3f(cx, cy + halfLen, cz);
            case Z -> new Vector3f(cx, cy, cz + halfLen);
        };
        for (int i = 0; i < n; i += 2) {
            int i1 = (i + 1) % n;
            int i2 = (i + 2) % n;
            list.add(orientedQuad(capA, ringA[i2], ringA[i1], ringA[i], u0, v0, u1, v1, center));
            list.add(orientedQuad(capB, ringB[i], ringB[i1], ringB[i2], u0, v0, u1, v1, center));
        }
        return new Pseudo3dShape(list);
    }

    /**
     * Creates a single (or double-sided) arbitrary 3D textured quad panel, ideal for screens,
     * optic lenses, holographic fins, and muzzle flashes.
     *
     * @param p0          corner 0
     * @param p1          corner 1
     * @param p2          corner 2
     * @param p3          corner 3
     * @param u0          left U
     * @param v0          top V
     * @param u1          right U
     * @param v1          bottom V
     * @param doubleSided whether to generate back-facing quad as well
     * @return panel shape
     */
    public static Pseudo3dShape quadPanel(
            Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3,
            float u0, float v0, float u1, float v1,
            boolean doubleSided
    ) {
        Objects.requireNonNull(p0);
        Objects.requireNonNull(p1);
        Objects.requireNonNull(p2);
        Objects.requireNonNull(p3);
        Vector3f n = computeNormal(p0, p1, p2);
        List<QuadFace> list = new ArrayList<>(doubleSided ? 2 : 1);
        list.add(new QuadFace(p0, u0, v1, p1, u1, v1, p2, u1, v0, p3, u0, v0, n));
        if (doubleSided) {
            list.add(new QuadFace(p3, u0, v0, p2, u1, v0, p1, u1, v1, p0, u0, v1, new Vector3f(n).negate()));
        }
        return new Pseudo3dShape(list);
    }

    private static QuadFace orientedQuad(
            Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3,
            float u0, float v0, float u1, float v1,
            Vector3f shapeCenter
    ) {
        Vector3f n = computeNormal(p0, p1, p2);
        Vector3f faceCenter = new Vector3f(p0).add(p1).add(p2).add(p3).mul(0.25F);
        Vector3f outward = faceCenter.sub(shapeCenter);
        if (n.dot(outward) < 0.0F) {
            // Flip winding order to keep CCW outward front-face
            n.negate();
            return new QuadFace(p3, u0, v0, p2, u1, v0, p1, u1, v1, p0, u0, v1, n);
        }
        return new QuadFace(p0, u0, v1, p1, u1, v1, p2, u1, v0, p3, u0, v0, n);
    }

    private static Vector3f computeNormal(Vector3f p0, Vector3f p1, Vector3f p2) {
        Vector3f e1 = new Vector3f(p1).sub(p0);
        Vector3f e2 = new Vector3f(p2).sub(p0);
        Vector3f cross = e1.cross(e2);
        if (cross.lengthSquared() < 1.0E-8F) {
            return new Vector3f(0.0F, 1.0F, 0.0F);
        }
        return cross.normalize();
    }
}
