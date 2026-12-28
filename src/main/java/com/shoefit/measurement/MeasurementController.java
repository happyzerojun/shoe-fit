package com.shoefit.measurement;

import com.shoefit.common.LoginMember;
import com.shoefit.funnel.FunnelCounts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/measurements")
@RequiredArgsConstructor
public class MeasurementController {

    private final MeasurementService measurementService;
    private final FunnelCounts funnelCounts;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeasurementResponse create(@LoginMember Long memberId, @Valid @RequestBody MeasurementRequest request,
                                      HttpServletRequest http) {
        MeasurementResponse saved = measurementService.create(memberId, request);
        funnelCounts.once(http.getSession(false), FunnelCounts.Step.RESULT);   // 저장이 끝난 뒤에만 센다
        return saved;
    }

    @GetMapping("/{id}")
    public MeasurementResponse get(@LoginMember Long memberId, @PathVariable Long id) {
        return measurementService.get(memberId, id);
    }

    @GetMapping
    public List<MeasurementResponse> listMine(@LoginMember Long memberId) {
        return measurementService.listMine(memberId);
    }
}
