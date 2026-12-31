package dev.freeframes.entity;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;

public interface PartAccess {
    List<ModelPart.Cube> freeframes$cubes();

    Map<String, ModelPart> freeframes$children();

    boolean freeframes$known(int generation);

    PartMesh freeframes$mesh();

    void freeframes$mesh(int generation, PartMesh mesh);
}
