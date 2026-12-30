package dev.loadweave.entity;

import java.util.Arrays;
import org.joml.Matrix4f;

final class PoseCache {
    static final int MISSING = -2;
    static final int REFUSED = -1;
    private Object[] owners = new Object[256];
    private Object[] states = new Object[256];
    private Matrix4f[] poses = new Matrix4f[256];
    private int[] bones = new int[256];
    private int size;

    private int slot(Object owner, Object state, Matrix4f pose) {
        int mask = owners.length - 1;
        int hash = System.identityHashCode(owner) * 31 + System.identityHashCode(state) + Float.floatToRawIntBits(pose.m30()) * 17
            + Float.floatToRawIntBits(pose.m32());
        int at = (hash ^ hash >>> 15) & mask;
        while (owners[at] != null && !(owners[at] == owner && states[at] == state && poses[at].equals(pose))) at = at + 1 & mask;
        return at;
    }

    int get(Object owner, Object state, Matrix4f pose) {
        int at = slot(owner, state, pose);
        return owners[at] == null ? MISSING : bones[at];
    }

    void put(Object owner, Object state, Matrix4f pose, int first) {
        if (size * 2 >= owners.length) grow();
        int at = slot(owner, state, pose);
        if (owners[at] == null) size++;
        owners[at] = owner;
        states[at] = state;
        poses[at] = pose;
        bones[at] = first;
    }

    private void grow() {
        var oldOwners = owners;
        var oldStates = states;
        var oldPoses = poses;
        var oldBones = bones;
        int capacity = owners.length * 2;
        owners = new Object[capacity];
        states = new Object[capacity];
        poses = new Matrix4f[capacity];
        bones = new int[capacity];
        size = 0;
        for (int i = 0; i < oldOwners.length; i++) if (oldOwners[i] != null) put(oldOwners[i], oldStates[i], oldPoses[i], oldBones[i]);
    }

    void clear() {
        if (size == 0) return;
        Arrays.fill(owners, null);
        Arrays.fill(states, null);
        Arrays.fill(poses, null);
        size = 0;
    }
}
