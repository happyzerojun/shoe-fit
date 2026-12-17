package com.shoefit.measurement;

import com.shoefit.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class FootMeasurerTest {

    // 보정값 0: 순수 기하 계산이 맞는지만 본다.
    final FootMeasurer measurer = new FootMeasurer(0, 0);

    /** mm 평면 → 사진 픽셀. 거의 바로 위에서(약 5° 기울여) 찍은 것처럼 원근을 준 변환(역방향 검증용). */
    public static ImagePoint photo(double xMm, double yMm) {
        return photo(xMm, yMm, 0.0002);
    }

    static ImagePoint photo(double xMm, double yMm, double perspective) {
        double w = perspective * yMm + 1;          // 먼 쪽(y 큰 쪽)이 작게 보인다
        double u = (11 * xMm + 2 * yMm + 300) / w;
        double v = (1.5 * xMm + 9 * yMm + 200) / w;
        return new ImagePoint(u, v);
    }

    public static FootPoints footOnPaper(double lengthMm, double widthMm, int startCorner) {
        List<ImagePoint> corners = List.of(photo(0, 0), photo(210, 0), photo(210, 297), photo(0, 297));
        List<ImagePoint> rotated = List.of(corners.get(startCorner % 4), corners.get((startCorner + 1) % 4),
                corners.get((startCorner + 2) % 4), corners.get((startCorner + 3) % 4));
        double heelY = 10, cx = 105, ballY = heelY + lengthMm * 0.72;
        return new FootPoints(rotated,
                photo(cx, heelY), photo(cx + 4, heelY + lengthMm),   // 발끝이 살짝 기울어도
                photo(cx - widthMm / 2, ballY), photo(cx + widthMm / 2, ballY));
    }

    @Test
    void 원근이_있는_사진에서도_실제_길이와_너비를_1mm_안으로_복원한다() {
        FootSize size = measurer.measure(footOnPaper(265, 102, 0));
        assertThat(size.lengthMm()).isCloseTo(Math.hypot(4, 265), org.assertj.core.data.Offset.offset(1.0));
        assertThat(size.ballWidthMm()).isCloseTo(102, org.assertj.core.data.Offset.offset(1.0));
    }

    @Test
    void 종이_모서리를_어디서부터_찍어도_결과가_같다() {
        double base = measurer.measure(footOnPaper(250, 98, 0)).lengthMm();
        for (int start = 1; start < 4; start++) {
            assertThat(measurer.measure(footOnPaper(250, 98, start)).lengthMm()).isEqualTo(base);
        }
    }

    @Test
    void 점이_종이_평면의_소실선_위에_찍혀도_500이_아니라_입력_오류로_답한다() {
        FootPoints ok = footOnPaper(260, 100, 0);
        // photo() 변환에서 y 를 무한히 키운 곳(소실점). 이 점은 종이 평면에서 무한대로 보내진다.
        ImagePoint vanishing = new ImagePoint(2 / 0.0002, 9 / 0.0002);
        FootPoints bad = new FootPoints(ok.paperCorners(), vanishing, ok.toe(), ok.ballInner(), ok.ballOuter());
        assertThatThrownBy(() -> measurer.measure(bad))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode()).isEqualTo("INVALID_POINTS");
    }

    @Test
    void 모서리_순서가_꼬이면_거부한다() {
        FootPoints ok = footOnPaper(260, 100, 0);
        List<ImagePoint> c = ok.paperCorners();
        FootPoints twisted = new FootPoints(List.of(c.get(0), c.get(2), c.get(1), c.get(3)),
                ok.heel(), ok.toe(), ok.ballInner(), ok.ballOuter());
        assertThatThrownBy(() -> measurer.measure(twisted))
                .isInstanceOf(BusinessException.class).hasMessageContaining("순서");
    }

    @Test
    void 시차_보정값만큼_줄여서_돌려준다() {
        FootSize raw = measurer.measure(footOnPaper(265, 102, 0));
        FootSize corrected = new FootMeasurer(-2.0, -3.5).measure(footOnPaper(265, 102, 0));
        assertThat(corrected.lengthMm()).isCloseTo(raw.lengthMm() - 2.0, org.assertj.core.data.Offset.offset(0.11));
        assertThat(corrected.ballWidthMm()).isCloseTo(raw.ballWidthMm() - 3.5, org.assertj.core.data.Offset.offset(0.11));
    }

    @Test
    void 비스듬히_찍은_사진은_다시_찍게_한다() {
        FootPoints ok = footOnPaper(260, 100, 0);
        List<ImagePoint> tilted = List.of(photo(0, 0, 0.0009), photo(210, 0, 0.0009), photo(210, 297, 0.0009), photo(0, 297, 0.0009));
        assertThatThrownBy(() -> measurer.measure(new FootPoints(tilted, ok.heel(), ok.toe(), ok.ballInner(), ok.ballOuter())))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TOO_TILTED");
    }

    @Test
    void 말이_안_되는_발_길이는_거부한다() {
        assertThatThrownBy(() -> measurer.measure(footOnPaper(120, 50, 0)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("LENGTH_OUT_OF_RANGE");
    }
}
