package com.unlimited.client.model.item;

/**
 * Material pass classification for {@link Pseudo3dPart} geometry inside Minecraft's
 * entity/item submission pipeline.
 */
public enum Pseudo3dMaterialMode {
    /** Opaque/cutout lit surface using {@code RenderTypes.entityCutout}. */
    SOLID,
    /** Alpha-tested cutout lit surface using {@code RenderTypes.entityCutout}. */
    CUTOUT,
    /** Alpha-blended lit surface (visor glass, holo lenses) using {@code RenderTypes.entityTranslucent}. */
    TRANSLUCENT,
    /** Full-bright self-illuminated surface (LED vents, muzzle flash, glowing screens) using {@code RenderTypes.entityTranslucentEmissive}. */
    EMISSIVE
}
