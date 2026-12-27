package com.shoefit.recommend;

import com.shoefit.measurement.ArchType;
import com.shoefit.measurement.ShoeType;
import com.shoefit.shoe.ShoeModel;
import com.shoefit.shoe.ShoeModelRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class FitCalculatorTest {

    @Autowired ShoeModelRepository shoeModels;

    ShoeModel model(String name) {
        return shoeModels.findAll().stream().filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void 작게_나오는_모델은_사이즈를_올린다() {
        FitInput in = new FitInput(261, 100, ArchType.NORMAL, ShoeType.RUNNING, 265, List.of());
        // 261 + 5(러닝 여유) = 266 → 270
        assertThat(FitCalculator.sizeFor(in, model("Pegasus 41"))).isEqualTo(270);
        // Adizero SL2 는 반 치수 작게(-5) → 271 → 275
        assertThat(FitCalculator.sizeFor(in, model("Adizero SL2"))).isEqualTo(275);
        // Cloudmonster 2 는 크게(+3) → 263 → 265
        assertThat(FitCalculator.sizeFor(in, model("Cloudmonster 2"))).isEqualTo(265);
    }

    @Test
    void 평발이면_안정화가_1순위다() {
        FitInput in = new FitInput(260, 100, ArchType.LOW, ShoeType.RUNNING, 265, List.of());
        FitCalculator.Scored top = FitCalculator.rank(in, shoeModels.findAll()).get(0);
        assertThat(top.model().getCategory()).isEqualTo(ShoeModel.Category.STABILITY);
    }

    @Test
    void 발볼이_아주_넓으면_와이드를_권하고_와이드_없는_모델은_좁다고_알린다() {
        FitInput in = new FitInput(260, 112, ArchType.UNKNOWN, ShoeType.RUNNING, 265, List.of());
        List<FitCalculator.Scored> ranked = FitCalculator.rank(in, shoeModels.findAll());
        assertThat(ranked.get(0).reason()).doesNotContain("좁게");
        assertThat(ranked.subList(0, 10)).anyMatch(FitCalculator.Scored::wide);
        FitCalculator.Scored noWide = ranked.stream().filter(s -> s.model().getName().equals("Endorphin Speed 4")).findFirst().orElseThrow();
        assertThat(noWide.reason()).contains("좁게");
    }

    @Test
    void 발가락_눌림이_있으면_앞코_넓은_모델을_우대한다() {
        FitInput plain = new FitInput(260, 98, ArchType.UNKNOWN, ShoeType.RUNNING, 265, List.of());
        FitInput squeeze = new FitInput(260, 98, ArchType.UNKNOWN, ShoeType.RUNNING, 265, List.of("새끼발가락 눌림"));
        double wideToebox = FitCalculator.score(squeeze, model("Cloudsurfer 7")).score()
                - FitCalculator.score(plain, model("Cloudsurfer 7")).score();
        assertThat(wideToebox).isPositive();
    }

    @Test
    void 경계에_가까우면_옆_사이즈를_함께_준다() {
        // 261 + 5 = 266 → 270, 아래 경계(265)에서 1mm 위 → 265 도 함께
        assertThat(FitCalculator.altSizeFor(261, ShoeType.RUNNING, 0, 2.0)).isEqualTo(265);
        // 264 + 5 = 269 → 270, 위 경계(270)까지 1mm → 275 도 함께
        assertThat(FitCalculator.altSizeFor(264, ShoeType.RUNNING, 0, 2.0)).isEqualTo(275);
        // 262.5 + 5 = 267.5 → 가운데라 한 사이즈만
        assertThat(FitCalculator.altSizeFor(262.5, ShoeType.RUNNING, 0, 2.0)).isNull();
        assertThat(FitCalculator.sizeBasis(263, ShoeType.RUNNING, -3)).isEqualTo("발 263mm + 러닝 여유 5mm + 작게 나오는 모델 3mm → 275mm");
    }

    @Test
    void 발바닥_모양을_모르고_많이_안_달리면_템포화를_1순위로_두지_않는다() {
        for (int len = 240; len <= 290; len += 5) {
            for (double ratio : new double[]{0.36, 0.38, 0.40, 0.42}) {
                FitInput in = new FitInput(len, len * ratio, ArchType.UNKNOWN, ShoeType.RUNNING, len + 5, List.of(), "0-10");
                FitCalculator.Scored top = FitCalculator.rank(in, shoeModels.findAll()).get(0);
                assertThat(top.model().getCategory()).as(len + "mm, 발볼 비율 " + ratio).isNotEqualTo(ShoeModel.Category.TEMPO);
            }
        }
    }

    @Test
    void 처음_신는_사람에게는_한국_공식몰에서_파는_모델을_1순위로_권한다() {
        var models = shoeModels.findByActiveTrue();
        for (double len : new double[]{235, 245, 255, 259, 265, 275, 285}) {
            for (double ratio : new double[]{0.36, 0.38, 0.40}) {
                var in = new FitInput(len, len * ratio, ArchType.UNKNOWN, ShoeType.RUNNING, (int) (Math.ceil((len + 5) / 5) * 5), List.of(), "0-10");
                var top = FitCalculator.rank(in, models).get(0);
                assertThat(top.model().getKrStatus()).as(len + "mm, 발볼 비율 " + ratio + " → " + top.model().getName())
                        .isIn(ShoeModel.KrStatus.ON_SALE, ShoeModel.KrStatus.CLEARANCE);
                System.out.println("TOP " + len + " " + ratio + " " + top.model().getBrand() + " " + top.model().getName() + " " + top.model().getKrStatus());
            }
        }
    }
}
