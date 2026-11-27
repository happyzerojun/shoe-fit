package com.shoefit.measurement;

/**
 * 원근 변환(호모그래피). 비스듬히 찍은 사진 속 A4 네 모서리를 실제 A4(210x297mm)에 맞추면,
 * 같은 바닥 평면 위의 다른 점(뒤꿈치, 발끝)도 mm 좌표로 옮길 수 있다.
 * OpenCV 없이 8x8 연립방정식을 직접 푼다(가우스 소거, 부분 피벗). 메모리·의존성 부담이 없다.
 */
final class Homography {

    private final double[] h; // h0..h7, h8 = 1

    private Homography(double[] h) {
        this.h = h;
    }

    /** src[i] → dst[i] 로 보내는 변환. 각 배열은 {x, y} 4개. */
    static Homography fromFourPoints(double[][] src, double[][] dst) {
        double[][] a = new double[8][9];
        for (int i = 0; i < 4; i++) {
            double x = src[i][0], y = src[i][1], u = dst[i][0], v = dst[i][1];
            a[2 * i] = new double[]{x, y, 1, 0, 0, 0, -u * x, -u * y, u};
            a[2 * i + 1] = new double[]{0, 0, 0, x, y, 1, -v * x, -v * y, v};
        }
        return new Homography(solve(a));
    }

    double[] map(double x, double y) {
        double w = h[6] * x + h[7] * y + 1;
        if (Math.abs(w) < 1e-12) throw new IllegalArgumentException("point at infinity");
        return new double[]{(h[0] * x + h[1] * y + h[2]) / w, (h[3] * x + h[4] * y + h[5]) / w};
    }

    private static double[] solve(double[][] a) {
        int n = 8;
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int r = col + 1; r < n; r++) {
                if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) pivot = r;
            }
            if (Math.abs(a[pivot][col]) < 1e-10) throw new IllegalArgumentException("degenerate corners");
            double[] tmp = a[col]; a[col] = a[pivot]; a[pivot] = tmp;
            for (int r = 0; r < n; r++) {
                if (r == col) continue;
                double f = a[r][col] / a[col][col];
                for (int c = col; c <= n; c++) a[r][c] -= f * a[col][c];
            }
        }
        double[] x = new double[n];
        for (int i = 0; i < n; i++) x[i] = a[i][n] / a[i][i];
        return x;
    }
}
