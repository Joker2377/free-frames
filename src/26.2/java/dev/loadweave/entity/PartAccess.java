package dev.loadweave.entity;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;

public interface PartAccess {
    List<ModelPart.Cube> loadweave$cubes();

    Map<String, ModelPart> loadweave$children();

    boolean loadweave$known(int generation);

    PartMesh loadweave$mesh();

    void loadweave$mesh(int generation, PartMesh mesh);
}
