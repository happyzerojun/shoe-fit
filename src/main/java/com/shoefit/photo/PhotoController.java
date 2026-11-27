package com.shoefit.photo;

import com.shoefit.common.LoginMember;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/photos")
@RequiredArgsConstructor
public class PhotoController {

    private final PhotoService photoService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse upload(@LoginMember Long memberId, @RequestParam("file") MultipartFile file) {
        Photo photo = photoService.upload(memberId, file);
        return new PhotoResponse(photo.getStorageKey(), photo.getExpiresAt());
    }

    public record PhotoResponse(String photoKey, LocalDateTime expiresAt) {}
}
