package com.shoefit.legal;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 없이 열리는 두 가지.
 * 1) 개인정보 처리방침의 문의 메일(SHOEFIT_CONTACT). 저장소에 적지 않는다.
 * 2) 안드로이드 앱(원스토어용 설치 파일)이 이 사이트와 같은 주인인지 확인하는 파일.
 *    확인되면 앱 위쪽에 주소창이 뜨지 않는다. ANDROID_PACKAGE_NAME, ANDROID_CERT_SHA256(여러 개면 쉼표). 없으면 빈 배열.
 */
@RestController
public class LegalController {
    private final String contact;
    private final List<Map<String, Object>> assetLinks;

    public LegalController(@Value("${shoefit.contact:}") String contact,
                           @Value("${shoefit.android.package-name:}") String packageName,
                           @Value("${shoefit.android.cert-sha256:}") String fingerprints) {
        this.contact = contact == null ? "" : contact.strip();
        List<String> prints = Arrays.stream(fingerprints.split(","))
                .map(String::strip).filter(s -> !s.isEmpty()).toList();
        this.assetLinks = packageName.isBlank() || prints.isEmpty() ? List.of() : List.of(Map.of(
                "relation", List.of("delegate_permission/common.handle_all_urls"),
                "target", Map.of(
                        "namespace", "android_app",
                        "package_name", packageName.strip(),
                        "sha256_cert_fingerprints", prints)));
    }

    @GetMapping("/legal/contact")
    public Map<String, String> contact() {
        return Map.of("email", contact);
    }

    @GetMapping("/.well-known/assetlinks.json")
    public ResponseEntity<List<Map<String, Object>>> assetLinks() {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .cacheControl(CacheControl.noCache())
                .body(assetLinks);
    }
}
