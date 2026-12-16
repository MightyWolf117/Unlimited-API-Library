# Unlimited API Library

**Unlimited** (`com.unlimited:unlimited:1.0.0`) is a modular API library for **Minecraft 26.3 / NeoForge 26.3.0.118 (Java 25)** designed to lift vanilla engine caps, standardize and modify entities without saturating the main thread, customize vector HUD & container UIs with persistent layout/viewmodel controls, render complex animated pseudo-3D items with diegetic 3D displays, and drive custom third-person player & humanoid interaction postures.

---

## Table of Contents

- [Requirements & Installation](#requirements--installation)
- [Core Architecture](#core-architecture)
  - [1. Engine Control, Uncapped Attributes & Combat](#1-engine-control-uncapped-attributes--combat)
  - [2. Entity Contracts, Sanitization & Dynamic Modifiers](#2-entity-contracts-sanitization--dynamic-modifiers)
  - [3. Vector UI, Slot Relocation & Configurable HUD Editor](#3-vector-ui-slot-relocation--configurable-hud-editor)
  - [4. Modern 3D Pseudo-Models, Animated Texture Shaders & Diegetic Screens](#4-modern-3d-pseudo-models-animated-texture-shaders--diegetic-screens)
  - [5. Viewmodel / Recoil Settings & Player Interaction Postures](#5-viewmodel--recoil-settings--player-interaction-postures)
- [Quick Start Guides](#quick-start-guides)
  - [Removing Vanilla Caps & Customizing Combat](#removing-vanilla-caps--customizing-combat)
  - [Defining a Standardized Entity & Dynamic Modifiers](#defining-a-standardized-entity--dynamic-modifiers)
  - [Creating a Configurable Vector HUD Overlay](#creating-a-configurable-vector-hud-overlay)
  - [Delivering a 3D Pseudo-Model & Animated Texture Asset](#delivering-a-3d-pseudo-model--animated-texture-asset)
  - [Configuring Two-Handed / Custom Player Postures](#configuring-two-handed--custom-player-postures)
- [Configuration Files](#configuration-files)
- [Building & Local Publishing](#building--local-publishing)

---

## Requirements & Installation

- **Minecraft**: `26.3`
- **NeoForge**: `26.3.0.118`
- **Java**: `25`
- **Mod ID**: `unlimited` (`mod_group_id = com.unlimited`, `version = 1.0.0`)

Add Unlimited to your NeoForge mod project after publishing to Maven Local (`./gradlew publishToMavenLocal`) or referencing the generated `./repo` Maven repository:

```groovy
repositories {
    mavenLocal()
}

dependencies {
    implementation "com.unlimited:unlimited:1.0.0"
}
```

---

## Core Architecture

### 1. Engine Control, Uncapped Attributes & Combat
Packages: `com.unlimited.engine`, `com.unlimited.handler`, `com.unlimited.mixin`

- **`AttributeLimitHandler` & `RangedAttributeMixin`**: Lifts hardcoded vanilla upper limits on `RangedAttribute` (such as `1024` max health, `30` armor, `20` armor toughness, and `2048` attack damage) while supporting explicit `setBounds(Holder<Attribute>, min, max)`, `setBoundsByDescription(...)`, and `unlimit(...)`.
- **`EnginePolicy` & `EngineControlHandler`**: Central policy toggles (`unlockAttributeLimits`, `allowZeroDamagePlayerAttacks`, `uncappedArmorMitigation`) initialized cleanly during mod startup.
- **`EntityStatsHandler` & `AttributeMapMixin`**: Safely attaches or reads attributes on entities at runtime without triggering null attribute-instance crashes (`ensureAttribute`, stat sheets).
- **`CombatEngineHandler` (`CombatRulesMixin`, `PlayerAttackMixin`)**: Prioritized rule pipelines (`PrioritizedRuleRegistry` + `RulePriority`) over player melee base damage (including zero-damage triggers), custom armor/magic mitigation formulas (bypassing vanilla's 80% cap), critical hits, incoming damage, knockback, and healing.
- **`InteractionHandler` & `EntityLifecycleHandler`**: Prioritized hooks over block/entity/item interactions, XP changes, spawns, equipment changes, and entity death.

### 2. Entity Contracts, Sanitization & Dynamic Modifiers
Packages: `com.unlimited.api.entity`, `com.unlimited.api.modifier`, `com.unlimited.api.sanitization`

- **`EntityStandardizationSpec` & `IStandardizedEntity`**: Standardized contracts for base attributes, physics (`EntityPhysicsProfile`), bounding dimensions, and behavior rules (`IEntityBehaviorContract`).
- **`VanillaSanitizer`**: Validates and clamps floats, vectors, health, scales, and physics inputs against `NaN`/`Infinity` or illegal values before passing entities into the vanilla engine.
- **`EntityStandardizationHandler`**: Applies registered specs by `EntityType` (`registerSpec`) or dynamic rules (`registerRule`), and provides `spawnStandardized(...)`.
- **`IEntityModifier` / `EntityModifier` & `EntityModifierHandler`**: Supports conditional attribute, model, and AI (`EntityAiProfile`, `IEntityAiModifier`) overrides evaluated with staggered tick intervals and budgeted asynchronous background workers (`MAIN_THREAD_APPLY_QUEUE`) so large entity counts do not saturate the main server thread.

### 3. Vector UI, Slot Relocation & Configurable HUD Editor
Packages: `com.unlimited.client.ui`, `com.unlimited.client.handler` (`VisualUiHandler`, `HudLayoutHandler`)

- **Screen & Container Control (`VisualUiHandler`)**:
  - Hide, wrap, or replace vanilla HUD layers (`hideHudLayer`, `replaceVanillaHudLayer`, `wrapVanillaHudLayer`, `registerOverlayAboveAll` / `Above` / `Below`).
  - Intercept and replace vanilla `Screen`s (`registerScreenReplacement`, `registerScreenInitPostRule`, background/foreground/tooltip rules).
  - Relocate vanilla `AbstractContainerMenu` `Slot` positions cleanly on client via `SlotMixin` (`VisualUiHandler.setSlotPosition` / `restoreSlotPositions`).
- **Complex Vector Geometry & Animation Engine**:
  - `UiShapes` + `PolygonRenderState`: Direct GPU quad/triangle submission for beveled octagonal panels (`fillChamferedPanel`), arbitrary polygons (`fillPolygon`, `strokePolygon`), slanted parallelograms (`fillParallelogram`), regular polygons (`fillRegularPolygon`), and smooth ring arcs (`fillArcRing`).
  - `UiAnimator`: Frame-rate-independent interpolation (`AnimatedValue`), color lerping (`lerpColor`), easing (`easeOutCubic`, `easeInOutCubic`, `easeOutBack`), and sinusoidal waves (`pulse01`, `oscillate`).
- **Native Game Settings Integration & Mouse HUD Editor (`HudLayoutHandler`, `HudLayoutEditorScreen`)**:
  - Injects a native HUD settings section into `VideoSettingsScreen` (via `OptionsSubScreenMixin`) and a quick button into `OptionsScreen`.
  - Any HUD overlay implementing `IConfigurableHudOverlay` and registered via `HudLayoutHandler.registerOverlayAboveAll(...)` can be dragged in a single click (`InputConstants.MOUSE_BUTTON_LEFT`) with center snap-assist guides, zoomed globally or per component (sliders or scroll wheel), toggled visible/hidden, and persisted automatically.

### 4. Modern 3D Pseudo-Models, Animated Texture Shaders & Diegetic Screens
Packages: `com.unlimited.client.model.item`, `com.unlimited.client.texture`, `com.unlimited.client.renderer.item`, `com.unlimited.client.handler` (`ModernItemHandler`)

- **Pseudo-3D Geometric Part Hierarchy**:
  - Build complex silhouettes from `Pseudo3dPart` trees using `Pseudo3dShape`: `box`, `taperedPrism` (sloped shrouds, grips, magazines), `chamferedBox` (beveled octagonal receivers), `cylinder` (multi-sided barrels/optics), and `quadPanel` (angled screens/lenses/flashes).
  - Attach `Pseudo3dAnimationChannel`s reacting to `RECOIL`, `RELOAD`, `HEAT`, `AMMO_RATIO`, `CHARGE`, `AIM`, `SWING`, `TIME_SIN`, and `TIME_SPIN` (including `VISIBILITY_THRESHOLD` gating).
- **Complex Multi-Pass Texture Animator (`ComplexTextureComposer`)**:
  - Backed by GPU `DynamicTexture` + `NativeImage`, blending creator-supplied PNG assets (`baseTexture` + `maskTexture`) or synthesized brushed-alloy plating with real-time per-pixel effects: `energy_pulse`, `scanline_shimmer`, `heat_glow`, `plasma_flow`, `circuit_pulse`, and `charge_meter`.
  - FPS-throttled and state-hashed so idle item stacks consume minimal CPU.
- **Asset Normalization & Auto-Fitting (`ItemAutoFitter`, `ModernItemJsonLoader`)**:
  - Creators author models in arbitrary local units inside `assets/<modid>/unlimited/items/<name>.json` (hot-reloaded on `F3+T`) and reference `"type": "unlimited:modern_item"` in `assets/<modid>/items/<name>.json`.
  - `ItemAutoFitter` automatically computes 3D bounds, centers around an optional `gripAnchor`, normalizes scale to Minecraft's canonical `[0..1]` item volume, computes GUI extents, and synthesizes calibrated transforms across `FIRST_PERSON_*`, `THIRD_PERSON_*`, `GUI`, `GROUND`, `FIXED`, and `HEAD` (while honoring manual `displayOverrides`).
- **3D Diegetic Interfaces (`DiegeticSurfaceSpec`, `IDiegeticSurfaceRenderer`)**:
  - Mount crisp full-bright vector panels and live 3D `Font` text (`ModernItemHandler.renderCrispScreenText`) directly onto angled weapon/tool surfaces (digital ammo counters, compass bars, heat gauges).

### 5. Viewmodel / Recoil Settings & Player Interaction Postures
Packages: `com.unlimited.client.model.player`, `com.unlimited.client.handler` (`ViewmodelConfigHandler`, `PlayerPoseHandler`), `com.unlimited.client.ui` (`WeaponViewmodelScreen`)

- **Interactive First-Person Viewmodel & Recoil Tuning (`WeaponViewmodelScreen`)**:
  - Exposed in `VideoSettingsScreen` (*Weapon Viewmodel...*) and from `HudLayoutEditorScreen`.
  - Adjusts persistent height (`offsetY`), horizontal offset (`offsetX`), depth (`offsetZ`), pitch/yaw angles, scale, recoil kick intensity, and vertical recoil drop/rise (`recoilDropAmount`) with sliders, direct canvas mouse dragging, scroll depth, and live *Test Recoil* / *Test Reload* buttons.
  - Bounded motion clamping keeps weapons inside configured view limits during continuous fire and reload cycles.
- **Third-Person Humanoid & Player Posture API (`PlayerPoseHandler`, `HumanoidModelMixin`)**:
  - Customize `head`, `body`, `mainArm`, `offArm` (auto-mirrored for left-handed players), `rightLeg`, and `leftLeg` poses via `IPlayerItemPoseProvider` per `Item`, model `Identifier`, or prioritized global rule.
  - Ready-to-use `ItemInteractionPosePresets` (`TWO_HANDED_FIREARM`, `ONE_HANDED_PISTOL`, `HEAVY_TWO_HANDED`, `TWO_HANDED_MELEE`) provide two-handed weapon cradling, vertical aim pitch tracking, recoil shoulder punch, tactical magazine reload reach, and melee swing arcs — configurable from Java or `"playerPose"` in model JSON.

---

## Quick Start Guides

### Removing Vanilla Caps & Customizing Combat

```java
// Raise or remove vanilla bounds during mod setup
AttributeLimitHandler.setBounds(Attributes.MAX_HEALTH, 1.0D, 1_000_000.0D);
AttributeLimitHandler.unlimit(Attributes.ARMOR);

// Replace vanilla's 80% armor mitigation cap with a custom formula
CombatEngineHandler.setArmorMitigationFormula((victim, damage, source, totalArmor, toughness) -> {
    double reduction = totalArmor / (totalArmor + 100.0D + damage);
    return (float) (damage * (1.0D - Math.min(0.95D, reduction)));
});
```

### Defining a Standardized Entity & Dynamic Modifiers

```java
EntityStandardizationSpec spec = EntityStandardizationSpec.builder()
        .baseAttribute(Attributes.MAX_HEALTH, 5000.0D)
        .baseAttribute(Attributes.ARMOR, 60.0D)
        .physics(EntityPhysicsProfile.builder().gravity(0.08D).scale(1.5D).build())
        .build();

EntityStandardizationHandler.registerSpec(MyEntities.BOSS.get(), spec);

// Register a dynamic modifier that boosts damage by +40% below 50% HP
EntityModifierHandler.registerModifier(
        EntityModifier.builder(Identifier.fromNamespaceAndPath("yourmod", "enrage"))
                .targetType(MyEntities.BOSS)
                .condition(entity -> entity.getHealth() < entity.getMaxHealth() * 0.5F)
                .evaluateEveryTicks(10)
                .addPercentTotalAttribute(Attributes.ATTACK_DAMAGE, 0.40D)
                .build()
);
```

### Creating a Configurable Vector HUD Overlay

```java
public final class MyStatusOverlay implements IConfigurableHudOverlay {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("yourmod", "status_hud");

    @Override public Identifier getOverlayId() { return ID; }
    @Override public Component getDisplayName() { return Component.literal("Tactical Status"); }

    @Override
    public UiRect getDefaultBounds(int screenWidth, int screenHeight) {
        return UiRect.of(12, screenHeight - 54, 180, 42);
    }

    @Override
    public void renderOverlay(GuiGraphicsExtractor g, DeltaTracker dt) {
        UiShapes.fillChamferedPanel(g, 12, g.guiHeight() - 54, 180, 42, 6.0F, 0xDF0D1629, 0xDF080E1B, 0xFF38BDF8);
    }
}

// In client setup:
HudLayoutHandler.registerOverlayAboveAll(new MyStatusOverlay());
```

### Delivering a 3D Pseudo-Model & Animated Texture Asset

1. **Minecraft item entry** at `assets/yourmod/items/plasma_carbine.json`:

```json
{
  "model": {
    "type": "unlimited:modern_item",
    "model": "yourmod:plasma_carbine"
  }
}
```

2. **Unlimited pseudo-3D asset definition** at `assets/yourmod/unlimited/items/plasma_carbine.json`:

```json
{
  "archetype": "firearm",
  "playerPose": "two_handed_firearm",
  "preferredSpan": 1.0,
  "gripAnchor": [0.0, -1.5, 2.0],
  "textures": {
    "chassis": {
      "width": 64,
      "height": 64,
      "baseTexture": "yourmod:textures/item/carbine_base.png",
      "maskTexture": "yourmod:textures/item/carbine_mask.png",
      "targetFps": 24.0,
      "effects": [
        { "type": "energy_pulse", "axis": "u", "speed": 2.0, "frequency": 5.0, "intensity": 0.65, "useMask": true },
        { "type": "heat_glow", "threshold": 0.1, "intensity": 0.9, "useMask": true }
      ]
    }
  },
  "parts": [
    {
      "id": "body",
      "material": "CUTOUT",
      "textureSlot": "chassis",
      "shapes": [
        { "type": "chamfered_box", "from": [-1.4, -1.2, -4.0], "to": [1.4, 1.3, 8.0], "bevel": 0.35 },
        { "type": "tapered_prism", "from": [-1.3, 1.2, -7.5], "to": [1.3, 2.8, 5.5], "topInsetX": 0.45, "topShiftZ": -0.4 },
        { "type": "cylinder", "center": [0.0, 0.2, -8.5], "radius": 0.42, "length": 5.5, "sides": 12, "axis": "Z" }
      ],
      "surfaces": [
        {
          "surfaceId": "ammo_counter",
          "center": [0.0, 3.1, 5.0],
          "rotation": [-20.0, 0.0, 0.0],
          "width": 2.2,
          "height": 1.4,
          "defaultLabel": "32"
        }
      ]
    }
  ]
}
```

> **Tip**: Override `IItemExtension.shouldCauseReequipAnimation` cleanly in custom weapon `Item` classes when updating `DataComponents` (ammo/heat/reload ticks) so Minecraft does not re-play the equip dip animation on every tick:
> ```java
> @Override
> public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
>     return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
> }
> ```

### Configuring Two-Handed / Custom Player Postures

Use `"playerPose"` in JSON (above), or register dynamic posture providers in Java:

```java
PlayerPoseHandler.registerModelPoseProvider(
        Identifier.fromNamespaceAndPath("yourmod", "plasma_carbine"),
        ctx -> ItemInteractionPosePresets.twoHandedFirearm(ctx)
);
```

---

## Configuration Files

Player-customizable client layouts and viewmodel adjustments are automatically saved in Minecraft's `config/` directory:
- `config/unlimited-hud-layout.json` — Global HUD scale, per-overlay drag offsets, per-overlay scales, and visibility toggles.
- `config/unlimited-viewmodel.json` — First-person weapon height/offset/depth/tilt/scale, recoil kick strength, and vertical recoil drop settings.

---

## Building & Local Publishing

Run inside the repository root:

```bash
# Compile, run checks, generate Javadoc, and assemble JARs
./gradlew build

# Publish artifacts (jar, sources, javadoc) to Maven Local (~/.m2) and ./repo
./gradlew publishToMavenLocal publishMavenJavaPublicationToLocalRepoRepository
```

---

## License

`All Rights Reserved` (see `gradle.properties` / `neoforge.mods.toml`).
