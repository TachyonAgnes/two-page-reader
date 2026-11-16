// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

public final class TurnGeometry {
    private TurnGeometry() { }
    public static float[] mesh(float progress, int direction, float width, float height, int columns, int rows) {
        if (width <= 0 || height <= 0 || columns < 1 || rows < 1) throw new IllegalArgumentException("Invalid mesh dimensions");
        float p = Math.max(0, Math.min(1, progress));
        double rotation = Math.PI * p;
        double bend = .48 * Math.sin(rotation) * Math.cos(rotation);
        float[] x = new float[columns + 1];
        float[] z = new float[columns + 1];
        for (int column = 1; column <= columns; column++) {
            double u = (column - .5) / columns;
            double angle = rotation + bend * Math.sin(Math.PI * u);
            x[column] = x[column - 1] + (float) (width / columns * Math.cos(angle));
            z[column] = z[column - 1] + (float) (width / columns * Math.sin(angle));
        }
        float[] vertices = new float[(columns + 1) * (rows + 1) * 2];
        int offset = 0;
        for (int row = 0; row <= rows; row++) {
            for (int column = 0; column <= columns; column++) {
                float perspective = 1f / (1f - z[column] / (width * 4f));
                vertices[offset++] = direction * x[column] * perspective;
                vertices[offset++] = height * .5f + (height * row / rows - height * .5f) * perspective;
            }
        }
        return vertices;
    }
    public static boolean backVisible(float progress) { return progress >= .5f; }
}
