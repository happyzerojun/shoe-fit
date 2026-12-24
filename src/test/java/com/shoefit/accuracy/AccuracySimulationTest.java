package com.shoefit.accuracy;

import com.shoefit.measurement.FootMeasurer;
import com.shoefit.recommend.FitCalculator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 정답을 아는 합성 촬영으로 측정부터 사이즈 고르기까지 자동으로 돌려 정확도를 잰다.
 *
 * 조정용(seed 101)으로만 보정값을 고르고(보정값_고르기), 확인용(seed 303, 조정에 쓰지 않음)으로 고치기 전·후를 비교한다.
 * 실제 사람 발과 손으로 잰 정확도가 아니다. 점 찍기 흔들림은 가정값이라 "어느 쪽이 더 나은가"를 보는 용도다.
 * 결과 표: build/reports/accuracy/accuracy.md
 */
class AccuracySimulationTest {

    // 예전 안내: "허리 높이에서 바로 위로". 서서 자기 발을 찍으니 카메라가 80~105cm 에 있고 종이가 화면에 작게 나온다.
    static final SyntheticCapture.Condition WAIST = new SyntheticCapture.Condition("허리 높이(예전 안내)", 800, 1050, 80, 4, 1600, 1.2, 1.5);
    // 새 안내: "종이가 화면을 거의 채우게(무릎 높이쯤)".
    static final SyntheticCapture.Condition CLOSE = new SyntheticCapture.Condition("종이가 화면을 채우게(새 안내)", 450, 650, 50, 4, 1600, 1.2, 1.5);
    // 조정용: 안내를 잘 따르는 사람과 아닌 사람이 섞인 경우.
    static final SyntheticCapture.Condition MIX = new SyntheticCapture.Condition("섞임 40~105cm", 400, 1050, 60, 4, 1600, 1.2, 1.5);

    static final long TUNE_SEED = 101, CHECK_SEED = 303;
    static final int PEOPLE = 4000;

    static FootMeasurer before() { return new FootMeasurer(-2.0, -3.5, 1.12); }
    static FootMeasurer after() { return new FootMeasurer(-2.25, -5.0, 1.2); }   // application.yml 운영값과 같게 유지

    @Test
    void 고치기_전후_비교와_회귀_기준() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("# 합성 측정 정확도 (확인용 seed " + CHECK_SEED + ", 조건마다 " + PEOPLE + "명)");
        lines.add("");
        lines.add("정답 사이즈 = 실제 더 긴 발 + 러닝 여유 5mm 를 5mm 단위로 올림(모델 차이 0). 사이즈 규칙 자체가 맞는지는 이 시험이 보지 않는다.");
        lines.add("");
        lines.add(AccuracyEvaluator.Result.header());
        var beforeWaist = AccuracyEvaluator.run("전: 허리 높이 안내, 한 사이즈", before(), WAIST, PEOPLE, CHECK_SEED, 0);
        var afterClose = AccuracyEvaluator.run("후: 새 안내, 경계면 두 사이즈", after(), CLOSE, PEOPLE, CHECK_SEED, FitCalculator.BOUNDARY_MARGIN_MM);
        var afterWaist = AccuracyEvaluator.run("후: 안내를 안 따르고 허리 높이", after(), WAIST, PEOPLE, CHECK_SEED, FitCalculator.BOUNDARY_MARGIN_MM);
        lines.add(beforeWaist.row());
        lines.add(afterClose.row());
        lines.add(afterWaist.row());
        lines.add(AccuracyEvaluator.run("(참고) 전 보정·기준 + 새 안내", before(), CLOSE, PEOPLE, CHECK_SEED, 0).row());
        for (double tap : new double[]{0.6, 2.0}) {
            lines.add(AccuracyEvaluator.run("전: 손떨림 " + tap, before(), WAIST.withTap(tap), PEOPLE, CHECK_SEED, 0).row());
            lines.add(AccuracyEvaluator.run("후: 손떨림 " + tap, after(), CLOSE.withTap(tap), PEOPLE, CHECK_SEED, FitCalculator.BOUNDARY_MARGIN_MM).row());
        }
        lines.add(AccuracyEvaluator.run("후: 해상도 1200", after(), CLOSE.withImage(1200), PEOPLE, CHECK_SEED, FitCalculator.BOUNDARY_MARGIN_MM).row());
        write(lines);

        // 회귀 기준(새 안내, 확인용). 보정값이나 계산을 바꿨을 때 이보다 나빠지면 실패한다.
        assertThat(Math.abs(afterClose.lenBias())).as("길이 평균오차").isLessThan(1.0);
        assertThat(afterClose.lenP95()).as("길이 95%% 오차").isLessThanOrEqualTo(7.0);
        assertThat(afterClose.retakePct()).as("다시 찍기 비율").isLessThanOrEqualTo(6.0);
        assertThat(afterClose.twoStepMissPct()).as("두 칸 이상 틀림").isLessThanOrEqualTo(4.0);
        assertThat(afterClose.coveredPct()).as("보여 준 사이즈에 정답 포함").isGreaterThanOrEqualTo(75.0);
        // 고친 뒤가 고치기 전보다 나빠지지 않는다.
        assertThat(afterClose.coveredPct()).isGreaterThan(beforeWaist.coveredPct());
        assertThat(afterWaist.retakePct()).isLessThanOrEqualTo(beforeWaist.retakePct());
    }

    /**
     * 공개 발 치수 자료로 만든 발(사이즈코리아 분포, 양발 차이 3mm)에 현실 요인을 하나씩 넣어 어디서 얼마나 틀리는지 잰다.
     * 83% 를 "두 사이즈 표시 몫"과 "계산·안내 개선 몫"으로 나누는 줄도 같이 낸다. 결과: build/reports/accuracy/accuracy-real.md
     */
    @Test
    void 현실_조건별_오차() throws IOException {
        var real = SyntheticCapture.Extras.NONE.real();
        double m = FitCalculator.BOUNDARY_MARGIN_MM;
        List<String> lines = new ArrayList<>();
        lines.add("# 현실 조건별 합성 측정 (확인용 seed " + CHECK_SEED + ", 조건마다 " + PEOPLE + "명, 사이즈코리아 발 분포)");
        lines.add("");
        lines.add("## 83%는 어디서 왔나");
        lines.add(AccuracyEvaluator.Result.header());
        var d0 = AccuracyEvaluator.run("전: 허리 높이, 한 사이즈", before(), WAIST, PEOPLE, CHECK_SEED, 0, real);
        var d1 = AccuracyEvaluator.run("전 계산 + 새 안내, 한 사이즈", before(), CLOSE, PEOPLE, CHECK_SEED, 0, real);
        var d2 = AccuracyEvaluator.run("후 계산 + 새 안내, 한 사이즈", after(), CLOSE, PEOPLE, CHECK_SEED, 0, real);
        var d3 = AccuracyEvaluator.run("후 계산 + 새 안내, 경계면 두 사이즈", after(), CLOSE, PEOPLE, CHECK_SEED, m, real);
        var d4 = AccuracyEvaluator.run("전: 허리 높이, 경계면 두 사이즈", before(), WAIST, PEOPLE, CHECK_SEED, m, real);
        for (var r : List.of(d0, d1, d2, d3, d4)) lines.add(r.row());
        lines.add("");
        lines.add("## 조건 하나씩 (후 계산 + 새 안내, 경계면 두 사이즈)");
        lines.add(AccuracyEvaluator.Result.header());
        var c = CLOSE;
        record Case(String name, SyntheticCapture.Condition cond, SyntheticCapture.Extras x) {}
        List<Case> cases = List.of(
                new Case("기준(현실 발 분포만)", c, real),
                new Case("둘째 발가락이 긴 40% 중 절반이 엄지 끝을 찍음", c, real.morton(0.4, 0.5)),
                new Case("양말(0~3mm 두꺼워짐)", c, real.sock(3)),
                new Case("종이 먼 쪽이 0~5mm 뜸", c, real.lift(5)),
                new Case("종이 먼 쪽이 0~10mm 뜸", c, real.lift(10)),
                new Case("뒤꿈치가 벽에서 0~5mm 떨어짐", c, real.heelGap(5)),
                new Case("렌즈 왜곡 남음(k1 0.05)", c, real.lens(0.05, 0.78)),
                new Case("초광각 렌즈(13mm, k1 0.1)", c, real.lens(0.10, 0.40)),
                new Case("비스듬히 찍음(기울기 8도, 옆 밀림 12cm)", new SyntheticCapture.Condition("비스듬", 450, 650, 120, 8, 1600, 1.2, 1.5), real),
                new Case("어두운 곳(점 고르기 흔들림 3mm)", new SyntheticCapture.Condition("어두움", 450, 650, 50, 4, 1600, 1.2, 3.0), real),
                new Case("돋보기 없이 손가락으로 찍음(11px)", c.withTap(11), real),
                new Case("안내 안 따르고 허리 높이", WAIST, real),
                new Case("나쁜 날: 엄지·양말·종이 뜸·뒤꿈치·왜곡 모두", c, real.morton(0.4, 0.5).sock(3).lift(5).heelGap(5).lens(0.05, 0.78)));
        for (var k : cases) lines.add(AccuracyEvaluator.run(k.name(), after(), k.cond(), PEOPLE, CHECK_SEED, m, k.x()).row());
        Path dir = Path.of("build", "reports", "accuracy");
        Files.createDirectories(dir);
        Files.write(dir.resolve("accuracy-real.md"), lines);
        lines.forEach(System.out::println);

        // 두 사이즈 표시만으로 이긴 게 아니다: 한 사이즈만 보여 줘도 고친 쪽이 낫다.
        assertThat(d2.coveredPct()).isGreaterThan(d0.coveredPct());
    }

    /** 보정값 다시 고르기. 조정용 seed 로만 고른다. ACCURACY_TUNE=1 일 때만 돈다(평소 빌드에서는 건너뜀). */
    @Test
    void 보정값_고르기() {
        assumeTrue("1".equals(System.getenv("ACCURACY_TUNE")));
        double bestL = 0, bestW = 0, bl = 1e9, bw = 1e9;
        for (double lc = -4; lc <= 1.01; lc += 0.25) {
            var r = AccuracyEvaluator.run("", new FootMeasurer(lc, -5.0, 1.2), MIX, 3000, TUNE_SEED, 0);
            if (Math.abs(r.lenBias()) < bl) { bl = Math.abs(r.lenBias()); bestL = lc; }
        }
        for (double wc = -7; wc <= 0.01; wc += 0.25) {
            var r = AccuracyEvaluator.run("", new FootMeasurer(bestL, wc, 1.2), MIX, 3000, TUNE_SEED, 0);
            if (Math.abs(r.widBias()) < bw) { bw = Math.abs(r.widBias()); bestW = wc; }
        }
        System.out.println("TUNED length-correction=" + bestL + " width-correction=" + bestW);
        for (double ratio : new double[]{1.12, 1.2, 1.3}) {
            System.out.println(AccuracyEvaluator.run("비스듬함 기준 " + ratio, new FootMeasurer(bestL, bestW, ratio), CLOSE, 3000, TUNE_SEED, 0).row());
        }
        for (double m : new double[]{0, 1.0, 1.5, 2.0, 2.5}) {
            System.out.println(AccuracyEvaluator.run("경계 " + m + "mm", new FootMeasurer(bestL, bestW, 1.2), CLOSE, 3000, TUNE_SEED, m).row());
        }
    }

    private static void write(List<String> lines) throws IOException {
        Path dir = Path.of("build", "reports", "accuracy");
        Files.createDirectories(dir);
        Files.write(dir.resolve("accuracy.md"), lines);
        lines.forEach(System.out::println);
    }
}
