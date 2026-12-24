package com.shoefit.accuracy;

import com.shoefit.common.BusinessException;
import com.shoefit.measurement.FootMeasurer;
import com.shoefit.measurement.FootSize;
import com.shoefit.measurement.ShoeType;
import com.shoefit.recommend.FitCalculator;

import java.util.Arrays;
import java.util.Locale;

/** 합성 촬영을 실제 측정 코드(FootMeasurer)와 사이즈 규칙(FitCalculator)에 그대로 넣어 오차를 센다. */
final class AccuracyEvaluator {

    /** 다시 찍기 사유별 횟수(진단용, 마지막 실행들의 누계). */
    static final java.util.Map<String, Integer> REASONS = new java.util.TreeMap<>();

    record Result(String label, int people, int accepted, double retakePct,
                  double lenBias, double lenSd, double lenP95, double widBias, double widP95,
                  double sizeMissPct, double twoStepMissPct, double coveredPct, double twoSizesShownPct) {

        String row() {
            return String.format(Locale.ROOT,
                    "| %s | %d | %.1f%% | %+.2f | %.2f | %.1f | %+.2f | %.1f | %.1f%% | %.1f%% | %.1f%% | %.1f%% |",
                    label, accepted, retakePct, lenBias, lenSd, lenP95, widBias, widP95,
                    sizeMissPct, twoStepMissPct, coveredPct, twoSizesShownPct);
        }

        static String header() {
            return "| 조건 | 통과 | 다시 찍기 | 길이 평균오차 | 길이 표준편차 | 길이 95% 오차 | 발볼 평균오차 | 발볼 95% 오차 | 사이즈 한 칸↑ 틀림 | 두 칸↑ 틀림 | 보여 준 사이즈에 정답 포함 | 두 사이즈 표시 |\n"
                    + "|---|---|---|---|---|---|---|---|---|---|---|---|";
        }
    }

    /** 두 발 측정값으로 신발 기준 길이를 고르는 방식. */
    interface Sizing { double length(double left, double right); }
    static final Sizing LONGER = Math::max;

    static Result run(String label, FootMeasurer measurer, SyntheticCapture.Condition c, int people, long seed,
                      double boundaryMarginMm) {
        return run(label, measurer, c, people, seed, boundaryMarginMm, LONGER);
    }

    static Result run(String label, FootMeasurer measurer, SyntheticCapture.Condition c, int people, long seed,
                      double boundaryMarginMm, Sizing sizing) {
        return run(label, measurer, c, people, seed, boundaryMarginMm, sizing, SyntheticCapture.Extras.NONE);
    }

    static Result run(String label, FootMeasurer measurer, SyntheticCapture.Condition c, int people, long seed,
                      double boundaryMarginMm, SyntheticCapture.Extras extras) {
        return run(label, measurer, c, people, seed, boundaryMarginMm, LONGER, extras);
    }

    static Result run(String label, FootMeasurer measurer, SyntheticCapture.Condition c, int people, long seed,
                      double boundaryMarginMm, Sizing sizing, SyntheticCapture.Extras extras) {
        SyntheticCapture gen = new SyntheticCapture(seed, extras);
        double[] lenErr = new double[people], widErr = new double[people];
        int ok = 0, retake = 0, miss = 0, miss2 = 0, covered = 0, twoShown = 0;
        for (int i = 0; i < people; i++) {
            SyntheticCapture.Sample s = gen.next(c);
            if (s.outOfFrame()) { retake++; REASONS.merge("OUT_OF_FRAME", 1, Integer::sum); continue; }
            FootSize l, r;
            try {
                l = measurer.measure(s.left());
                r = measurer.measure(s.right());
            } catch (BusinessException e) {
                retake++;
                REASONS.merge(e.getCode(), 1, Integer::sum);
                continue;
            }
            if (Math.abs(l.lengthMm() - r.lengthMm()) > 15) { retake++; continue; }
            double len = sizing.length(l.lengthMm(), r.lengthMm());
            double wid = Math.max(l.ballWidthMm(), r.ballWidthMm());
            lenErr[ok] = len - s.trueLongerLengthMm();
            widErr[ok] = wid - s.trueWidthMm();
            ok++;
            int truth = FitCalculator.sizeFor(s.trueLongerLengthMm(), ShoeType.RUNNING, 0);
            int shown = FitCalculator.sizeFor(len, ShoeType.RUNNING, 0);
            Integer alt = FitCalculator.altSizeFor(len, ShoeType.RUNNING, 0, boundaryMarginMm);
            if (alt != null) twoShown++;
            if (truth != shown) miss++;
            if (Math.abs(truth - shown) >= 10) miss2++;
            if (truth == shown || (alt != null && truth == alt)) covered++;
        }
        double[] le = Arrays.copyOf(lenErr, ok), we = Arrays.copyOf(widErr, ok);
        return new Result(label, people, ok, 100.0 * retake / people,
                mean(le), sd(le), p95abs(le), mean(we), p95abs(we),
                100.0 * miss / ok, 100.0 * miss2 / ok, 100.0 * covered / ok, 100.0 * twoShown / ok);
    }

    static double mean(double[] a) { return Arrays.stream(a).average().orElse(Double.NaN); }

    static double sd(double[] a) {
        double m = mean(a);
        return Math.sqrt(Arrays.stream(a).map(x -> (x - m) * (x - m)).average().orElse(Double.NaN));
    }

    static double p95abs(double[] a) {
        double[] s = Arrays.stream(a).map(Math::abs).sorted().toArray();
        return s.length == 0 ? Double.NaN : s[(int) Math.floor(0.95 * (s.length - 1))];
    }

    static double median(double[] a) {
        double[] s = a.clone();
        Arrays.sort(s);
        return s[s.length / 2];
    }
}
