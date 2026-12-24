package com.shoefit.common;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 첫 화면(GitHub Pages, 항상 바로 뜸)이 잠든 무료 서버를 깨우고 다 깼는지 확인하는 용도.
 * 무료 서버는 한동안 요청이 없으면 잠들고, 깨는 동안에는 Render 영어 로딩 화면이 대신 뜬다.
 * 그래서 첫 화면은 다른 곳에 두고, 여기서 JSON 이 오면 "준비됨"으로 본다. DB 를 건드리지 않는다.
 */
@RestController
public class PingController {

    @CrossOrigin(origins = "${shoefit.landing-origin:https://happyzerojun.github.io}", methods = org.springframework.web.bind.annotation.RequestMethod.GET)
    @GetMapping("/api/ping")
    public Map<String, Boolean> ping() {
        return Map.of("ok", true);
    }
}
