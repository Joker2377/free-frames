package dev.loadweave.entity;

public interface MeshModel {
    PartMesh loadweave$mesh(int generation);

    void loadweave$mesh(int generation, PartMesh mesh);

    boolean loadweave$known(int generation);
}
