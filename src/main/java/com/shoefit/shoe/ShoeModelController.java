package com.shoefit.shoe;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/shoe-models")
@RequiredArgsConstructor
public class ShoeModelController {

    private final ShoeModelRepository shoeModelRepository;

    @GetMapping
    public List<ShoeModelResponse> list() {
        return shoeModelRepository.findByActiveTrueOrderByBrandAscNameAsc().stream()
                .map(ShoeModelResponse::from)
                .toList();
    }

    public record ShoeModelResponse(Long id, String brand, String name, String category,
                                    int lengthBiasMm, BigDecimal toeboxWidthMm, BigDecimal widestMm, boolean hasWide) {
        static ShoeModelResponse from(ShoeModel m) {
            return new ShoeModelResponse(m.getId(), m.getBrand(), m.getName(), m.getCategory().name(),
                    m.getLengthBiasMm(), m.getToeboxWidthMm(), m.getWidestMm(), m.isHasWide());
        }
    }
}
