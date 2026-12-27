package com.shoefit.recommend;

import com.shoefit.measurement.ArchType;
import com.shoefit.measurement.ShoeType;
import com.shoefit.shoe.ShoeModel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 모델별 사이즈와 적합도 점수. 아래 상수는 모두 "가정"이고, 착화 후기(fit_feedback)로 다시 맞춘다.
 *
 * 사이즈: 국내 표기(mm)는 대략 발 길이 기준이라, 러닝화는 +5mm 여유(가정)를 더하고
 *        모델이 작게 나오면(length_bias 음수) 그만큼 올린 뒤 5mm 단위로 올림한다.
 * 발볼: RunRepeat 의 가장 넓은 곳 내부 폭은 US M9(약 270mm) 기준이므로 사이즈 비율로 늘리거나 줄인다(가정).
 */
public final class FitCalculator {

    static final int RUNNING_ALLOWANCE_MM = 5;
    static final double REFERENCE_SIZE_MM = 270.0;
    /**
     * 보통 발(길이의 약 38.5%)은 RunRepeat 내부 폭보다 약 7mm 넓다(갑피가 늘어나 감싸므로 정상).
     * 그래서 "보통보다 얼마나 더 넓은가"(relative)로 판단한다. 가정값.
     */
    static final double NORMAL_OVER_MM = 7.0;
    static final double TIGHT_MARGIN_MM = 6.0;     // 보통보다 이만큼 더 넓으면 와이드 권장
    static final double DEFAULT_TOEBOX_MM = 73.0;
    /** 경계에서 이 거리(mm) 안이면 두 사이즈를 보여 준다. 합성 측정 시험(AccuracySimulationTest)으로 정했다. */
    public static final double BOUNDARY_MARGIN_MM = 2.0;
    static final double TEMPO_PENALTY = 2.5;
    /** 한국 공식몰 판매를 확인하지 못한 모델(UNKNOWN)은 뒤로. 재고 정리 중(CLEARANCE)은 조금만. 살 수 없는 신발을 1순위로 권하지 않기 위해. */
    static final double KR_UNKNOWN_PENALTY = 1.5;
    static final double KR_CLEARANCE_PENALTY = 0.5;

    private FitCalculator() {}

    public record Scored(ShoeModel model, int sizeMm, double score, boolean wide, String reason) {}

    public static List<Scored> rank(FitInput in, List<ShoeModel> models) {
        List<Scored> result = new ArrayList<>();
        for (ShoeModel m : models) {
            result.add(score(in, m));
        }
        result.sort(Comparator.comparingDouble(Scored::score).reversed()
                .thenComparing(s -> s.model().getId()));
        return result;
    }

    static int sizeFor(FitInput in, ShoeModel m) {
        return sizeFor(in.footLengthMm(), in.shoeType(), m.getLengthBiasMm());
    }

    /** 발 길이 + 러닝 여유 − 모델 길이 차이를 5mm 단위로 올림. 측정·추천·정확도 시험이 같은 규칙을 쓴다. */
    public static int sizeFor(double footLengthMm, ShoeType type, int lengthBiasMm) {
        int size = (int) (Math.ceil(target(footLengthMm, type, lengthBiasMm) / 5.0) * 5);
        return clamp(size);
    }

    /**
     * 측정값이 사이즈 경계에서 marginMm 안이면 옆 사이즈도 함께 보여 준다(집에서 찍은 사진은 몇 mm 오차가 있다).
     * 경계 바로 위면 한 치수 작은 쪽, 경계 바로 아래(올림 직전)면 한 치수 큰 쪽. 아니면 null.
     */
    public static Integer altSizeFor(double footLengthMm, ShoeType type, int lengthBiasMm, double marginMm) {
        double t = target(footLengthMm, type, lengthBiasMm);
        int size = (int) (Math.ceil(t / 5.0) * 5);
        double aboveLower = t - (size - 5);
        double belowUpper = size - t;
        Integer alt = null;
        if (aboveLower < marginMm) alt = size - 5;
        else if (belowUpper < marginMm) alt = size + 5;
        if (alt == null) return null;
        int a = clamp(alt);
        return a == clamp(size) ? null : a;
    }

    static Integer altSizeFor(FitInput in, ShoeModel m) {
        return altSizeFor(in.footLengthMm(), in.shoeType(), m.getLengthBiasMm(), BOUNDARY_MARGIN_MM);
    }

    /** 사이즈를 고른 계산을 사람이 읽을 문장으로. 예: "발 263mm + 러닝 여유 5mm + 작게 나오는 모델 3mm → 270mm" */
    public static String sizeBasis(double footLengthMm, ShoeType type, int lengthBiasMm) {
        StringBuilder sb = new StringBuilder("발 ").append(fmt(footLengthMm)).append("mm");
        if (type == ShoeType.RUNNING) sb.append(" + 러닝 여유 ").append(RUNNING_ALLOWANCE_MM).append("mm");
        if (lengthBiasMm < 0) sb.append(" + 작게 나오는 모델 ").append(-lengthBiasMm).append("mm");
        if (lengthBiasMm > 0) sb.append(" − 크게 나오는 모델 ").append(lengthBiasMm).append("mm");
        return sb.append(" → ").append(sizeFor(footLengthMm, type, lengthBiasMm)).append("mm").toString();
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
    }

    private static double target(double footLengthMm, ShoeType type, int lengthBiasMm) {
        return footLengthMm + (type == ShoeType.RUNNING ? RUNNING_ALLOWANCE_MM : 0) - lengthBiasMm;
    }

    private static int clamp(int size) {
        return Math.max(220, Math.min(310, size));
    }

    static Scored score(FitInput in, ShoeModel m) {
        int size = sizeFor(in, m);
        List<String> why = new ArrayList<>();
        double score = 0;

        // 1) 발볼: 신발 내부 폭(사이즈 보정)과 비교
        boolean wide = false;
        if (m.getWidestMm() != null) {
            double shoeWidth = m.getWidestMm().doubleValue() * size / REFERENCE_SIZE_MM;
            double over = in.ballWidthMm() - shoeWidth - NORMAL_OVER_MM;
            if (over > TIGHT_MARGIN_MM && m.isHasWide()) {
                wide = true;
                score -= 1.0;
                why.add("발볼이 넓어 와이드(2E) 권장");
            } else if (over > TIGHT_MARGIN_MM) {
                score -= 4.0;
                why.add("발볼이 좁게 느껴질 수 있음");
            } else {
                score += 3.0 - Math.abs(over) * 0.4;
                if (over < -4) why.add("발볼이 여유 있음");
                else why.add("발볼이 잘 맞음");
            }
        }

        // 2) 앞코 폭: 발가락 눌림을 겪었다면 넓은 앞코 우대
        double toebox = m.getToeboxWidthMm() == null ? DEFAULT_TOEBOX_MM : m.getToeboxWidthMm().doubleValue();
        boolean toeSqueeze = in.discomforts().stream()
                .anyMatch(d -> d.contains("새끼발가락") || d.contains("발볼") || d.contains("엄지"));
        if (toeSqueeze) {
            score += (toebox - DEFAULT_TOEBOX_MM) * 0.5;
            if (toebox >= 74) why.add("앞코가 넓어 발가락 눌림이 덜함");
        }

        // 3) 아치: 평발은 안정화, 요족은 쿠션 우대
        ShoeModel.Category c = m.getCategory();
        if (in.archType() == ArchType.LOW && c == ShoeModel.Category.STABILITY) { score += 2.0; why.add("평발에 맞는 안정화"); }
        if (in.archType() == ArchType.HIGH && c == ShoeModel.Category.CUSHION) { score += 1.5; why.add("높은 아치에 맞는 쿠션화"); }
        if (in.archType() == ArchType.NORMAL && c == ShoeModel.Category.DAILY) { score += 1.0; why.add("데일리 러닝용"); }
        // 발바닥 모양을 모르면 무난한 데일리화를 먼저. 많이 달리지 않으면 템포화는 뒤로(첫 러닝화로 권하기 어려움).
        if (in.archType() == ArchType.UNKNOWN && c == ShoeModel.Category.DAILY) { score += 1.0; why.add("처음 신기 무난한 데일리 러닝용"); }
        if (c == ShoeModel.Category.TEMPO && !in.trainsALot()) { score -= TEMPO_PENALTY; }
        if (m.getKrStatus() == ShoeModel.KrStatus.UNKNOWN) score -= KR_UNKNOWN_PENALTY;
        else if (m.getKrStatus() == ShoeModel.KrStatus.CLEARANCE) score -= KR_CLEARANCE_PENALTY;

        // 4) 길이 표기 차이 안내
        if (m.getLengthBiasMm() < 0) why.add("작게 나와 " + size + "mm 권장");
        else if (m.getLengthBiasMm() > 0) why.add("크게 나와 " + size + "mm 권장");

        if (Math.abs(size - in.usualSize()) >= 10) {
            why.add("평소(" + in.usualSize() + "mm)와 " + Math.abs(size - in.usualSize()) + "mm 차이, 재측정 권장");
        }
        return new Scored(m, size, score, wide, String.join(", ", why));
    }
}
