package com.unlimited.client.model;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;

/**
 * Contract for custom or replacement entity model definitions registered through {@link com.unlimited.client.handler.VisualModelHandler}.
 */
public interface IVisualModel {

    /**
     * Returns the {@link ModelLayerLocation} identifying this model layer.
     *
     * @return model layer location
     */
    ModelLayerLocation getLayerLocation();

    /**
     * Builds the {@link LayerDefinition} geometry and texture dimensions for this model.
     *
     * @return layer definition
     */
    LayerDefinition createLayerDefinition();
}
