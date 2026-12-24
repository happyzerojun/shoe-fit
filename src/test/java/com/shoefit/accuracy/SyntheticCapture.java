package com.shoefit.accuracy;

import com.shoefit.measurement.FootPoints;
import com.shoefit.measurement.ImagePoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 정답(실제 발 길이·볼 너비)을 아는 합성 촬영.
 *
 * 사진 픽셀을 그리지 않고 3D 장면을 핀홀 카메라로 투영해, 사용자가 찍었을 점 좌표를 만든다.
 * 서버는 사진을 읽지 않고 점 좌표로만 계산하므로, 측정 오차를 만드는 원인은 모두 여기서 흉내 낼 수 있다.
 * - 원근: 카메라 높이, 종이 중심에서 벗어난 위치, 기울기
 * - 시차: 발끝(5~12mm)·볼 가장자리(10~22mm)가 바닥보다 떠 있음
 * - 해상도: 올린 사진 긴 변(1600px 또는 1200px)과 화면 표시 폭(약 380px)의 비율
 * - 점 찍기: 화면에서 손가락 위치 흔들림(css px) + 어디를 끝점으로 보느냐(mm)
 * - 발: 좌우 길이 차이, 발 축 기울어짐
 * 그림자·종이 색·조명은 계산에 직접 들어가지 않고 "사람이 점을 얼마나 정확히 찍나"를 바꾼다.
 * 그래서 점 찍기 흔들림 크기를 바꿔 가며 그 영향을 대신 본다(실제 사람 손을 대신하지는 못함).
 */
final class SyntheticCapture {

    /** 촬영 조건 묶음. */
    record Condition(String name, double heightMinMm, double heightMaxMm, double offsetSdMm,
                     double jitterDeg, int imageLongSide, double tapSdCssPx, double pickSdMm) {
        Condition withTap(double css) {
            return new Condition(name, heightMinMm, heightMaxMm, offsetSdMm, jitterDeg, imageLongSide, css, pickSdMm);
        }
        Condition withImage(int side) {
            return new Condition(name, heightMinMm, heightMaxMm, offsetSdMm, jitterDeg, side, tapSdCssPx, pickSdMm);
        }
    }

    /**
     * 현실 요인(기본은 모두 꺼짐). 근거: docs/정확도-시험.md "가정값과 출처".
     * realFeet: 사이즈코리아 5차 남녀 발길이·발너비 분포(남 253±11.4/101±5.1, 여 232±9.8/92±4.8mm)로 발을 만든다.
     * mortonShare: 둘째 발가락이 더 긴 사람 비율(메타분석 40%). wrongToeShare: 그중 엄지발가락 끝을 찍는 비율(가정).
     * sockMm: 양말 두께로 길이·너비가 늘어나는 양(자료 없음, 가정). paperLiftMm: 종이 먼 쪽 두 모서리가 뜬 높이.
     * k1: 렌즈 방사 왜곡(휴대폰 보정 뒤 남는 양, 가정). focalRatio: 초점거리/긴 변(0.78 기본, 0.4 초광각).
     * heelGapMm: 뒤꿈치가 벽에서 떨어진 최대 거리(사용자는 벽선 위를 찍음).
     */
    record Extras(boolean realFeet, double mortonShare, double wrongToeShare, double sockMm, double paperLiftMm,
                  double k1, double focalRatio, double heelGapMm) {
        static final Extras NONE = new Extras(false, 0, 0, 0, 0, 0, FOCAL_RATIO, 0);
        Extras real() { return new Extras(true, mortonShare, wrongToeShare, sockMm, paperLiftMm, k1, focalRatio, heelGapMm); }
        Extras morton(double share, double wrong) { return new Extras(realFeet, share, wrong, sockMm, paperLiftMm, k1, focalRatio, heelGapMm); }
        Extras sock(double mm) { return new Extras(realFeet, mortonShare, wrongToeShare, mm, paperLiftMm, k1, focalRatio, heelGapMm); }
        Extras lift(double mm) { return new Extras(realFeet, mortonShare, wrongToeShare, sockMm, mm, k1, focalRatio, heelGapMm); }
        Extras lens(double k, double f) { return new Extras(realFeet, mortonShare, wrongToeShare, sockMm, paperLiftMm, k, f, heelGapMm); }
        Extras heelGap(double mm) { return new Extras(realFeet, mortonShare, wrongToeShare, sockMm, paperLiftMm, k1, focalRatio, mm); }
    }

    /** 한 사람의 정답과 두 발 사진의 점. */
    record Sample(double trueLongerLengthMm, double trueWidthMm, FootPoints left, FootPoints right, boolean outOfFrame) {}

    static final double DISPLAY_WIDTH_CSS = 380;   // 폰 화면에서 사진이 보이는 폭(css px)
    static final double FOCAL_RATIO = 0.78;        // 초점거리/긴 변(일반 휴대폰 기본 카메라, 26mm 환산 안팎)

    private final Random rnd;
    private final Extras x;

    SyntheticCapture(long seed) {
        this(seed, Extras.NONE);
    }

    SyntheticCapture(long seed, Extras extras) {
        this.rnd = new Random(seed);
        this.x = extras;
    }

    Sample next(Condition c) {
        double length, ratio;
        if (x.realFeet()) {
            boolean male = rnd.nextBoolean();
            length = male ? 253 + rnd.nextGaussian() * 11.4 : 232 + rnd.nextGaussian() * 9.8;
            double width = male ? 101 + (length - 253) * 0.25 + rnd.nextGaussian() * 4.5
                                : 92 + (length - 232) * 0.25 + rnd.nextGaussian() * 4.2;
            ratio = width / length;
        } else {
            length = uniform(225, 295);
            ratio = uniform(0.35, 0.43);
        }
        // 좌우 길이 차이: 대부분 2mm 안팎, 열 명 중 한 명은 4~10mm
        // 실제 발 분포에서는 4mm 넘게 차이 나는 사람이 약 19%(SATRA 2018) → 표준편차 3mm 정규분포(4mm 초과 18%).
        double diff = x.realFeet() ? rnd.nextGaussian() * 3.0
                : rnd.nextDouble() < 0.1 ? Math.signum(rnd.nextGaussian()) * uniform(4, 10) : rnd.nextGaussian() * 2.0;
        double leftLen = length + diff / 2, rightLen = length - diff / 2;
        double width = length * ratio;
        boolean[] out = {false};
        FootPoints l = shoot(c, leftLen, width, out);
        FootPoints r = shoot(c, rightLen, width + rnd.nextGaussian(), out);
        return new Sample(Math.max(leftLen, rightLen), width, l, r, out[0]);
    }

    private FootPoints shoot(Condition c, double len, double width, boolean[] out) {
        // 장면(mm): A4 세로, y=0 변이 벽. 뒤꿈치는 벽선 위.
        double axis = Math.toRadians(rnd.nextGaussian() * 3);
        double hx = 105 + rnd.nextGaussian() * 8;
        double toeH = uniform(5, 12), ballH = uniform(10, 22);
        double by = len * uniform(0.69, 0.75);
        // 양말: 실제 발보다 겉이 커진다. 정답(len, width)은 맨발 기준 그대로 둔다.
        double sock = x.sockMm() > 0 ? uniform(0, x.sockMm()) : 0;
        double gap = x.heelGapMm() > 0 ? uniform(0, x.heelGapMm()) : 0;   // 뒤꿈치가 벽에서 떨어짐
        double toeLen = len + sock;
        // 둘째 발가락이 더 긴 사람이 엄지 끝을 찍으면 그만큼 짧게 찍힌다.
        if (rnd.nextDouble() < x.mortonShare() && rnd.nextDouble() < x.wrongToeShare()) toeLen -= uniform(1, 5);
        double w = width + sock;
        double lift = x.paperLiftMm() > 0 ? uniform(0, x.paperLiftMm()) : 0;
        double[][] scene = {
                {0, 0, 0}, {210, 0, 0}, {210, 297, lift}, {0, 297, lift},
                {hx, 0, 0},
                along(hx, axis, 0, gap + toeLen, toeH),
                along(hx, axis, -w / 2, gap + by, ballH),
                along(hx, axis, w / 2, gap + by, ballH),
        };
        // 어디를 끝점으로 보느냐(3D, mm): 뒤꿈치는 벽선을 따라, 발끝은 길이 방향, 볼은 폭 방향 흔들림.
        scene[4][0] += rnd.nextGaussian() * 2;
        scene[4][1] += Math.abs(rnd.nextGaussian()) * c.pickSdMm() * 0.5;
        scene[5][1] += rnd.nextGaussian() * c.pickSdMm();
        scene[6][0] += rnd.nextGaussian() * c.pickSdMm();
        scene[7][0] += rnd.nextGaussian() * c.pickSdMm();

        int longSide = c.imageLongSide();
        int shortSide = longSide * 3 / 4;
        double f = x.focalRatio() * longSide;
        double h = uniform(c.heightMinMm(), c.heightMaxMm());
        double[] cam = {105 + rnd.nextGaussian() * c.offsetSdMm(), 148 + rnd.nextGaussian() * c.offsetSdMm(), h};
        // 종이 가운데를 겨누고, 손 떨림만큼 더 기울인다.
        double[][] rot = lookAt(cam, new double[]{105, 148, 0},
                Math.toRadians(rnd.nextGaussian() * c.jitterDeg()), Math.toRadians(rnd.nextGaussian() * c.jitterDeg()));
        double imgPerCss = shortSide / DISPLAY_WIDTH_CSS;  // 세로 사진: 화면 폭 = 짧은 변
        double tapSdPx = c.tapSdCssPx() * imgPerCss;

        List<ImagePoint> pts = new ArrayList<>();
        for (double[] p : scene) {
            double[] uv = distort(project(p, cam, rot, f, shortSide / 2.0, longSide / 2.0), shortSide / 2.0, longSide / 2.0, longSide);
            double u = uv[0] + rnd.nextGaussian() * tapSdPx, v = uv[1] + rnd.nextGaussian() * tapSdPx;
            if (u < 0 || v < 0 || u > shortSide || v > longSide) out[0] = true;
            pts.add(new ImagePoint(Math.max(0, u), Math.max(0, v)));
        }
        return new FootPoints(pts.subList(0, 4), pts.get(4), pts.get(5), pts.get(6), pts.get(7));
    }

    /** 방사 왜곡: 화면 가운데에서 멀수록 r(1 + k1 r²) 만큼 밀린다(r 은 긴 변의 절반으로 나눈 거리). */
    private double[] distort(double[] uv, double cx, double cy, int longSide) {
        if (x.k1() == 0) return uv;
        double nx = (uv[0] - cx) / (longSide / 2.0), ny = (uv[1] - cy) / (longSide / 2.0);
        double s = 1 + x.k1() * (nx * nx + ny * ny);
        return new double[]{cx + nx * s * longSide / 2.0, cy + ny * s * longSide / 2.0};
    }

    private static double[] along(double hx, double axis, double side, double forward, double z) {
        double x = hx + side * Math.cos(axis) + forward * Math.sin(axis);
        double y = -side * Math.sin(axis) + forward * Math.cos(axis);
        return new double[]{x, y, z};
    }

    /** 카메라 좌표계 행렬(행: 오른쪽, 아래, 앞). */
    private static double[][] lookAt(double[] cam, double[] target, double tiltA, double tiltB) {
        double[] fwd = norm(sub(target, cam));
        double[] upHint = {0, 1, 0};   // 화면 위쪽이 종이의 +y(발끝 쪽)
        double[] right = norm(cross(fwd, upHint));
        double[] down = cross(fwd, right);
        double[][] r = {right, down, fwd};
        return mul(rotY(tiltB), mul(rotX(tiltA), r));
    }

    private static double[] project(double[] p, double[] cam, double[][] r, double f, double cx, double cy) {
        double[] d = sub(p, cam);
        double x = dot(r[0], d), y = dot(r[1], d), z = dot(r[2], d);
        return new double[]{cx + f * x / z, cy + f * y / z};
    }

    private double uniform(double a, double b) {
        return a + (b - a) * rnd.nextDouble();
    }

    private static double[][] rotX(double a) {
        return new double[][]{{1, 0, 0}, {0, Math.cos(a), -Math.sin(a)}, {0, Math.sin(a), Math.cos(a)}};
    }

    private static double[][] rotY(double a) {
        return new double[][]{{Math.cos(a), 0, Math.sin(a)}, {0, 1, 0}, {-Math.sin(a), 0, Math.cos(a)}};
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] c = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) c[i][j] += a[i][k] * b[k][j];
        return c;
    }

    private static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
    private static double[] norm(double[] a) {
        double n = Math.sqrt(dot(a, a));
        return new double[]{a[0] / n, a[1] / n, a[2] / n};
    }
}
