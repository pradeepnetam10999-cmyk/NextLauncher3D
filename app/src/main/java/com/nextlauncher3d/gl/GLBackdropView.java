package com.nextlauncher3d.gl;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import com.nextlauncher3d.theme.ThemeManager;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Upgraded OpenGL ES 2.0 3D engine rendered transparently over the HD 3D wallpaper:
 * - 4 live scenes: Orbital Grid, Warp Starfield, Matrix Wave, Minimal Clear
 * - Dynamic accent/secondary colors synced with active theme
 * - Dual parallax camera (page swipe + gyroscope/accelerometer tilt)
 * - Pulse shockwave on tap/actions
 */
public class GLBackdropView extends GLSurfaceView {
    private final SceneRenderer renderer;

    public GLBackdropView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        getHolder().setFormat(PixelFormat.TRANSLUCENT);
        setZOrderMediaOverlay(false);
        renderer = new SceneRenderer();
        setRenderer(renderer);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
    }

    public void setPageOffset(float offset) {
        renderer.targetParallax = offset;
    }

    public void setTilt(float tx, float ty) {
        renderer.targetTiltX = tx;
        renderer.targetTiltY = ty;
    }

    public void setSceneMode(int mode) {
        renderer.sceneMode = mode;
    }

    public void setThemeColors(int accent, int secondary) {
        renderer.accentR = Color.red(accent) / 255f;
        renderer.accentG = Color.green(accent) / 255f;
        renderer.accentB = Color.blue(accent) / 255f;
        renderer.secR = Color.red(secondary) / 255f;
        renderer.secG = Color.green(secondary) / 255f;
        renderer.secB = Color.blue(secondary) / 255f;
    }

    public void triggerPulse() {
        renderer.pulse = 1.0f;
    }

    private static final class SceneRenderer implements Renderer {
        private static final String VERT_SHADER =
                "uniform mat4 uMVP;" +
                "attribute vec3 aPos;" +
                "uniform float uPointSize;" +
                "void main() {" +
                "  gl_Position = uMVP * vec4(aPos, 1.0);" +
                "  gl_PointSize = uPointSize;" +
                "}";

        private static final String FRAG_SHADER =
                "precision mediump float;" +
                "uniform vec4 uColor;" +
                "void main() {" +
                "  gl_FragColor = uColor;" +
                "}";

        private int program;
        private int aPosLoc;
        private int uMvpLoc;
        private int uColorLoc;
        private int uPointSizeLoc;

        private final float[] projMatrix = new float[16];
        private final float[] viewMatrix = new float[16];
        private final float[] modelMatrix = new float[16];
        private final float[] mvMatrix = new float[16];
        private final float[] mvpMatrix = new float[16];

        private FloatBuffer gridBuffer;
        private int gridVertexCount;

        private FloatBuffer ringBuffer;
        private int ringVertexCount;

        private FloatBuffer starBuffer;
        private final float[] starCoords = new float[180 * 3];
        private final int starCount = 180;

        private FloatBuffer waveBuffer;
        private int waveVertexCount;

        private float time = 0f;
        private float currentParallax = 0f;
        private float currentTiltX = 0f;
        private float currentTiltY = 0f;

        volatile float targetParallax = 0f;
        volatile float targetTiltX = 0f;
        volatile float targetTiltY = 0f;
        volatile int sceneMode = ThemeManager.SCENE_ORBITAL_GRID;
        volatile float pulse = 0f;

        volatile float accentR = 0.0f, accentG = 0.90f, accentB = 1.0f;
        volatile float secR = 0.16f, secG = 0.47f, secB = 1.0f;

        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0f, 0f, 0f, 0f); // Fully transparent over HD wallpaper!
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

            int vs = compileShader(GLES20.GL_VERTEX_SHADER, VERT_SHADER);
            int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAG_SHADER);
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, vs);
            GLES20.glAttachShader(program, fs);
            GLES20.glLinkProgram(program);

            aPosLoc = GLES20.glGetAttribLocation(program, "aPos");
            uMvpLoc = GLES20.glGetUniformLocation(program, "uMVP");
            uColorLoc = GLES20.glGetUniformLocation(program, "uColor");
            uPointSizeLoc = GLES20.glGetUniformLocation(program, "uPointSize");

            buildPerspectiveGrid();
            buildOrbitalRing();
            buildStarfield();
            buildWaveLines();
        }

        private void buildPerspectiveGrid() {
            int lines = 16;
            float half = 14f;
            float step = (half * 2f) / lines;
            float[] coords = new float[(lines + 1) * 2 * 2 * 3];
            int idx = 0;
            for (int i = 0; i <= lines; i++) {
                float p = -half + i * step;
                coords[idx++] = p; coords[idx++] = 0f; coords[idx++] = -half;
                coords[idx++] = p; coords[idx++] = 0f; coords[idx++] = half;
                coords[idx++] = -half; coords[idx++] = 0f; coords[idx++] = p;
                coords[idx++] = half;  coords[idx++] = 0f; coords[idx++] = p;
            }
            gridVertexCount = idx / 3;
            gridBuffer = toFloatBuffer(coords);
        }

        private void buildOrbitalRing() {
            int segs = 80;
            float[] coords = new float[segs * 3];
            float radius = 2.65f;
            for (int i = 0; i < segs; i++) {
                double angle = (i / (double) segs) * Math.PI * 2.0;
                coords[i * 3] = (float) (Math.cos(angle) * radius);
                coords[i * 3 + 1] = 0f;
                coords[i * 3 + 2] = (float) (Math.sin(angle) * radius);
            }
            ringVertexCount = segs;
            ringBuffer = toFloatBuffer(coords);
        }

        private void buildStarfield() {
            Random rng = new Random(2026L);
            for (int i = 0; i < starCount; i++) {
                starCoords[i * 3] = (rng.nextFloat() - 0.5f) * 20f;
                starCoords[i * 3 + 1] = (rng.nextFloat() - 0.45f) * 16f;
                starCoords[i * 3 + 2] = -2f - rng.nextFloat() * 18f;
            }
            starBuffer = toFloatBuffer(starCoords);
        }

        private void buildWaveLines() {
            int segs = 40;
            float[] coords = new float[segs * 3];
            waveVertexCount = segs;
            waveBuffer = toFloatBuffer(coords);
        }

        private FloatBuffer toFloatBuffer(float[] data) {
            ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
            bb.order(ByteOrder.nativeOrder());
            FloatBuffer fb = bb.asFloatBuffer();
            fb.put(data);
            fb.position(0);
            return fb;
        }

        private int compileShader(int type, String src) {
            int shader = GLES20.glCreateShader(type);
            GLES20.glShaderSource(shader, src);
            GLES20.glCompileShader(shader);
            return shader;
        }

        @Override
        public void onSurfaceChanged(GL10 gl, int width, int height) {
            GLES20.glViewport(0, 0, width, height);
            float ratio = (float) width / Math.max(1, height);
            Matrix.perspectiveM(projMatrix, 0, 52f, ratio, 0.5f, 60f);
        }

        @Override
        public void onDrawFrame(GL10 gl) {
            time += 0.016f;
            currentParallax += (targetParallax - currentParallax) * 0.12f;
            currentTiltX += (targetTiltX - currentTiltX) * 0.10f;
            currentTiltY += (targetTiltY - currentTiltY) * 0.10f;
            if (pulse > 0f) pulse = Math.max(0f, pulse - 0.025f);

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            if (sceneMode == ThemeManager.SCENE_MINIMAL) return;

            GLES20.glUseProgram(program);
            GLES20.glEnableVertexAttribArray(aPosLoc);

            float camX = currentParallax * 2.0f + currentTiltX * 1.1f + (float) Math.sin(time * 0.28f) * 0.25f;
            float camY = 1.4f + currentTiltY * 0.8f + (float) Math.cos(time * 0.22f) * 0.12f;
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, 7.2f, currentParallax * 0.5f, 0.2f, -4f, 0f, 1f, 0f);

            if (sceneMode == ThemeManager.SCENE_WARP_STARS) {
                // Warp-speed drifting starfield
                for (int i = 0; i < starCount; i++) {
                    starCoords[i * 3 + 2] += 0.14f + pulse * 0.28f;
                    if (starCoords[i * 3 + 2] > 4f) {
                        starCoords[i * 3 + 2] = -20f;
                    }
                }
                starBuffer.position(0);
                starBuffer.put(starCoords);
                starBuffer.position(0);

                Matrix.setIdentityM(modelMatrix, 0);
                drawPrimitives(starBuffer, starCount, GLES20.GL_POINTS, 5.2f + pulse * 3f,
                        accentR, accentG, accentB, 0.82f);

                // Subtle warp ring
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, 0f, 1.0f, -3.5f);
                Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f);
                Matrix.rotateM(modelMatrix, 0, time * 26f, 0f, 1f, 0f);
                float s = 0.85f + pulse * 0.35f;
                Matrix.scaleM(modelMatrix, 0, s, s, s);
                GLES20.glLineWidth(2.0f);
                drawPrimitives(ringBuffer, ringVertexCount, GLES20.GL_LINE_LOOP, 1f,
                        secR, secG, secB, 0.45f + pulse * 0.3f);

            } else if (sceneMode == ThemeManager.SCENE_MATRIX_WAVE) {
                // 3D undulating sine-wave energy ribbons
                for (int row = 0; row < 6; row++) {
                    float z = -1.0f - row * 1.6f;
                    float yBase = -2.2f + row * 0.35f;
                    waveBuffer.position(0);
                    for (int i = 0; i < waveVertexCount; i++) {
                        float x = -7.5f + i * (15f / (waveVertexCount - 1));
                        float y = yBase + (float) Math.sin(x * 0.75f + time * 2.2f + row * 0.9f) * (0.45f + pulse * 0.35f);
                        waveBuffer.put(x);
                        waveBuffer.put(y);
                        waveBuffer.put(z);
                    }
                    waveBuffer.position(0);
                    Matrix.setIdentityM(modelMatrix, 0);
                    GLES20.glLineWidth(2.0f);
                    boolean even = (row % 2 == 0);
                    drawPrimitives(waveBuffer, waveVertexCount, GLES20.GL_LINE_STRIP, 1f,
                            even ? accentR : secR, even ? accentG : secG, even ? accentB : secB,
                            Math.max(0.18f, 0.55f - row * 0.06f) + pulse * 0.2f);
                }
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.rotateM(modelMatrix, 0, time * 3.0f, 0f, 1f, 0f);
                drawPrimitives(starBuffer, 90, GLES20.GL_POINTS, 3.6f, accentR, accentG, accentB, 0.65f);

            } else {
                // Classic Next Launcher 3D Orbital Grid
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.rotateM(modelMatrix, 0, time * 2.4f + currentParallax * 10f, 0f, 1f, 0f);
                drawPrimitives(starBuffer, 120, GLES20.GL_POINTS, 3.8f, accentR, accentG, accentB, 0.65f);

                float zDrift = (time * 0.9f) % 1.75f;
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, 0f, -2.9f, zDrift - 4f);
                GLES20.glLineWidth(1.4f);
                drawPrimitives(gridBuffer, gridVertexCount, GLES20.GL_LINES, 1f,
                        accentR, accentG, accentB, 0.20f + pulse * 0.22f);

                float ringScale = 1.0f + pulse * 0.22f;
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, 0f, 1.15f, -2.8f);
                Matrix.rotateM(modelMatrix, 0, 72f, 1f, 0f, 0f);
                Matrix.rotateM(modelMatrix, 0, time * 15f + currentParallax * 24f, 0f, 1f, 0.2f);
                Matrix.scaleM(modelMatrix, 0, ringScale, ringScale, ringScale);
                GLES20.glLineWidth(2.4f);
                drawPrimitives(ringBuffer, ringVertexCount, GLES20.GL_LINE_LOOP, 1f,
                        accentR, accentG, accentB, 0.44f + pulse * 0.35f);

                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, 0f, 1.15f, -2.8f);
                Matrix.rotateM(modelMatrix, 0, -56f, 1f, 0.4f, 0f);
                Matrix.rotateM(modelMatrix, 0, -time * 22f - currentParallax * 18f, 0f, 1f, 0f);
                Matrix.scaleM(modelMatrix, 0, 0.72f + pulse * 0.14f, 0.72f, 0.72f + pulse * 0.14f);
                GLES20.glLineWidth(1.9f);
                drawPrimitives(ringBuffer, ringVertexCount, GLES20.GL_LINE_LOOP, 1f,
                        secR, secG, secB, 0.38f + pulse * 0.3f);
            }

            GLES20.glDisableVertexAttribArray(aPosLoc);
        }

        private void drawPrimitives(FloatBuffer buffer, int count, int mode, float pointSize,
                                    float r, float g, float b, float a) {
            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0);
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0);
            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0);
            GLES20.glUniform4f(uColorLoc, r, g, b, a);
            GLES20.glUniform1f(uPointSizeLoc, pointSize);
            buffer.position(0);
            GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 12, buffer);
            GLES20.glDrawArrays(mode, 0, count);
        }
    }
}
