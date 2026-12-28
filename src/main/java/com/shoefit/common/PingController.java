package com.shoefit.common;

import com.shoefit.funnel.FunnelCounts;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 첫 화면(GitHub Pages, 항상 바로 뜸)이 잠든 무료 서버를 깨우고 다 깼는지 확인하는 용도.
 * 무료 서버는 한동안 요청이 없으면 잠들고, 깨는 동안에는 Render 영어 로딩 화면이 대신 뜬다.
 * 그래서 첫 화면은 다른 곳에 두고, 여기서 JSON 이 오면 "준비됨"으로 본다. DB 를 건드리지 않는다.
 * visit=1 이면 첫 화면을 연 것으로 센다(메모리에만 더하고 나중에 모아 쓴다). 깨우는 동안 여러 번 부르므로 첫 화면이 한 번만 붙인다.
 */
@RestController
@RequiredArgsConstructor
public class PingController {

    private final FunnelCounts funnelCounts;

    @CrossOrigin(origins = "${shoefit.landing-origin:https://happyzerojun.github.io}", methods = org.springframework.web.bind.annotation.RequestMethod.GET)
    @GetMapping("/api/ping")
    public Map<String, Boolean> ping(@RequestParam(defaultValue = "false") boolean visit,
                                     @RequestParam(required = false) String from) {
        if (visit) funnelCounts.visit(from);
        return Map.of("ok", true);
    }
}
