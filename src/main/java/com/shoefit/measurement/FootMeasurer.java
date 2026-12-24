package com.shoefit.measurement;

import com.shoefit.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 점 좌표 → 발 길이·볼 너비(mm).
 *
 * A4 를 세로로 놓고 발을 긴 변 방향으로 올린다는 전제다. 사용자가 어느 모서리부터 찍었는지 모르므로
 * 세로(210x297)·가로(297x210) 두 가지로 계산해 보고, 발 축(뒤꿈치→발끝)이 297mm 변과 나란한 쪽을 고른다.
 */
@Component
public class FootMeasurer {

    private static final double[][] PORTRAIT = {{0, 0}, {210, 0}, {210, 297}, {0, 297}};
    private static final double[][] LANDSCAPE = {{0, 0}, {297, 0}, {297, 210}, {0, 210}};

    /**
     * 시차 보정값(mm). 발끝·볼이 바닥보다 떠 있어 바로 위에서 찍어도 조금 크게 재진다.
     * 지금 값은 합성 측정 시험(AccuracySimulationTest) 추정치라서 임시다.
     * 실사용자 착화 후기(fit_feedback: 작다/맞다/크다)가 쌓이면 그 평균으로 다시 맞춘다.
     */
    private final double lengthCorrectionMm;
    private final double widthCorrectionMm;

    private final double maxEdgeRatio;

    public FootMeasurer(double lengthCorrectionMm, double widthCorrectionMm) {
        this(lengthCorrectionMm, widthCorrectionMm, MAX_EDGE_RATIO);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public FootMeasurer(@Value("${shoefit.measure.length-correction-mm:-2.25}") double lengthCorrectionMm,
                        @Value("${shoefit.measure.width-correction-mm:-5.0}") double widthCorrectionMm,
                        @Value("${shoefit.measure.max-edge-ratio:1.2}") double maxEdgeRatio) {
        this.lengthCorrectionMm = lengthCorrectionMm;
        this.widthCorrectionMm = widthCorrectionMm;
        this.maxEdgeRatio = maxEdgeRatio;
    }

    public FootSize measure(FootPoints p) {
        double[][] corners = toArray(p.paperCorners());
        checkConvex(corners);
        checkStraightDown(corners, maxEdgeRatio);
        try {
            return compute(corners, p);
        } catch (IllegalArgumentException e) {
            // 변환이 퇴화했거나 점이 무한대로 보내지는 위치(소실선 위)에 찍힌 경우. 예전엔 500 이 났다.
            throw invalidPoints();
        }
    }

    private FootSize compute(double[][] corners, FootPoints p) {
        Homography h = Homography.fromFourPoints(corners, PORTRAIT);
        double[] heel = map(h, p.heel());
        double[] toe = map(h, p.toe());
        if (Math.abs(toe[0] - heel[0]) > Math.abs(toe[1] - heel[1])) {
            h = Homography.fromFourPoints(corners, LANDSCAPE);
            heel = map(h, p.heel());
            toe = map(h, p.toe());
        }
        double length = round1(dist(heel, toe) + lengthCorrectionMm);
        double width = round1(dist(map(h, p.ballInner()), map(h, p.ballOuter())) + widthCorrectionMm);
        // NaN 은 아래 범위 비교를 모두 통과해 버리므로 먼저 거른다(저장할 때 BigDecimal 변환에서 500).
        if (!Double.isFinite(length) || !Double.isFinite(width)) throw invalidPoints();

        if (length < 180 || length > 330) {
            throw new BusinessException("LENGTH_OUT_OF_RANGE",
                    "발 길이가 " + length + "mm로 나왔어요. 종이 모서리와 뒤꿈치·발끝 점을 다시 확인해 주세요.");
        }
        double ratio = width / length;
        if (ratio < 0.30 || ratio > 0.50) {
            throw new BusinessException("WIDTH_OUT_OF_RANGE",
                    "볼 너비가 " + width + "mm로 나왔어요. 볼 양 끝 점을 다시 확인해 주세요.");
        }
        return new FootSize(length, width);
    }

    // 네 점이 볼록 사각형이 아니면(순서가 꼬였거나 한 점이 안쪽) 변환이 뒤틀린다.
    private static void checkConvex(double[][] c) {
        int sign = 0;
        for (int i = 0; i < 4; i++) {
            double[] a = c[i], b = c[(i + 1) % 4], d = c[(i + 2) % 4];
            double cross = (b[0] - a[0]) * (d[1] - b[1]) - (b[1] - a[1]) * (d[0] - b[0]);
            if (Math.abs(cross) < 1e-6) throw invalidCorners();
            int s = cross > 0 ? 1 : -1;
            if (sign == 0) sign = s;
            else if (s != sign) throw invalidCorners();
        }
    }

    /**
     * 비스듬히 찍으면 바닥보다 높은 곳(발끝 8mm, 볼 18mm 안팎)이 시차 때문에 멀리 밀려 보여 발이 커진다.
     * 3D 카메라 시뮬레이션: 45cm 높이에서 30° 기울이면 길이 +7mm(한 치수 이상). 종이 마주보는 변의
     * 화면상 길이 비율로 기울기를 추정해, 많이 기울면 다시 찍게 한다.
     * 1.12 는 가까이(약 50cm) 찍은 사진의 19%를 막았지만 정확도는 그대로여서(합성 시험) 운영값은 1.2 로 둔다.
     */
    static final double MAX_EDGE_RATIO = 1.12;

    private static void checkStraightDown(double[][] c, double maxEdgeRatio) {
        double r1 = ratio(len(c[0], c[1]), len(c[2], c[3]));
        double r2 = ratio(len(c[1], c[2]), len(c[3], c[0]));
        if (Math.max(r1, r2) > maxEdgeRatio) {
            throw new BusinessException("TOO_TILTED",
                    "사진이 비스듬해요. 휴대폰을 종이 바로 위에서 바닥과 나란하게 들고 다시 찍어 주세요.");
        }
    }

    private static double len(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static double ratio(double a, double b) {
        return Math.max(a, b) / Math.min(a, b);
    }

    private static BusinessException invalidPoints() {
        return new BusinessException("INVALID_POINTS", "점 위치로 계산할 수 없어요. 종이 모서리와 발 점을 다시 찍어 주세요.");
    }

    private static BusinessException invalidCorners() {
        return new BusinessException("INVALID_PAPER_CORNERS", "종이 네 모서리를 한 바퀴 도는 순서로 찍어 주세요.");
    }

    private static double[][] toArray(List<ImagePoint> pts) {
        double[][] a = new double[4][];
        for (int i = 0; i < 4; i++) a[i] = new double[]{pts.get(i).x(), pts.get(i).y()};
        return a;
    }

    private static double[] map(Homography h, ImagePoint p) {
        return h.map(p.x(), p.y());
    }

    private static double dist(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
