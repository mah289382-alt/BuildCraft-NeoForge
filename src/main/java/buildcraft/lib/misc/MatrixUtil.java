/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.Map;

import org.joml.AxisAngle4f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.google.common.collect.ImmutableMap;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;

/** <b>Porting note:</b> {@code javax.vecmath} (removed) -> JOML. Note that JOML's {@code AxisAngle4f} constructor
 * takes the angle <i>first</i> ({@code (angle, x, y, z)}), the opposite order to {@code javax.vecmath}'s
 * {@code (x, y, z, angle)} - {@code Matrix4f.setTranslation}/{@code setRotation} (in-place, preserving the rest of
 * the matrix) -> {@code translation}/{@code rotation} (resets the whole matrix to a pure translation/rotation,
 * which is what every call site here already wanted, since each was called immediately after {@code setIdentity}).
 * {@code Point3f.transform(Matrix4f)} -> {@code Matrix4f.transformPosition(Vector3f)}. */
public class MatrixUtil {
    /** Rotation map for gates */
    private static final Map<Direction, Matrix4f> rotationMap;

    static {
        ImmutableMap.Builder<Direction, Matrix4f> builder = ImmutableMap.builder();
        for (Direction face : Direction.values()) {
            Matrix4f mat = new Matrix4f();

            if (face == Direction.WEST) {
                builder.put(face, mat);
                continue;
            }
            mat.translation(0.5f, 0.5f, 0.5f);
            Matrix4f m2 = new Matrix4f();

            if (face.getAxis() == Axis.Y) {
                AxisAngle4f axisAngle = new AxisAngle4f((float) Math.PI * 0.5f * -face.getStepY(), 0, 0, 1);
                m2.rotation(axisAngle);
                mat.mul(m2);

                m2.rotation(new AxisAngle4f((float) Math.PI * (1 + face.getStepY() * 0.5f), 1, 0, 0));
                mat.mul(m2);
            } else {
                int ang;
                if (face == Direction.EAST) ang = 2;
                else if (face == Direction.NORTH) ang = 3;
                else ang = 1;
                AxisAngle4f axisAngle = new AxisAngle4f((float) Math.PI * 0.5f * ang, 0, 1, 0);
                m2.rotation(axisAngle);
                mat.mul(m2);
            }

            m2.translation(-0.5f, -0.5f, -0.5f);
            mat.mul(m2);
            builder.put(face, mat);
        }
        rotationMap = builder.build();
    }

    /** Rotates towards the given face, assuming what you want to rotate from is WEST. */
    public static Matrix4f rotateTowardsFace(Direction face) {
        return new Matrix4f(rotationMap.get(face));
    }

    /** Rotates towards the given face, from the specified face */
    public static Matrix4f rotateTowardsFace(Direction from, Direction to) {
        Matrix4f fromMatrix = new Matrix4f(rotateTowardsFace(from));
        // Because we want to do the opposite of what this does
        fromMatrix.invert();

        Matrix4f toMatrix = rotateTowardsFace(to);
        Matrix4f result = new Matrix4f(toMatrix);
        result.mul(fromMatrix);
        return result;
    }

    public static AABB multiply(AABB box, Matrix4f matrix) {
        Vector3f min = new Vector3f((float) box.minX, (float) box.minY, (float) box.minZ);
        Vector3f max = new Vector3f((float) box.maxX, (float) box.maxY, (float) box.maxZ);
        matrix.transformPosition(min);
        matrix.transformPosition(max);
        return new AABB(min.x, min.y, min.z, max.x, max.y, max.z);
    }

    public static AABB[] multiplyAll(AABB[] boxes, Matrix4f matrix) {
        AABB[] result = new AABB[boxes.length];
        for (int i = 0; i < boxes.length; i++) {
            result[i] = multiply(boxes[i], matrix);
        }
        return result;
    }
}
