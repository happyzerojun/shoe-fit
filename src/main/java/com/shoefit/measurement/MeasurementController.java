package com.shoefit.measurement;

import com.shoefit.common.LoginMember;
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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeasurementResponse create(@LoginMember Long memberId, @Valid @RequestBody MeasurementRequest request) {
        return measurementService.create(memberId, request);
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
