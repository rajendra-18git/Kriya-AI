package ai.taskpilot.ai.service;

import ai.taskpilot.ai.dto.TranscribeResponse;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface SpeechToTextService {
    TranscribeResponse transcribe(UUID userId, MultipartFile file, Double clientDurationSeconds, String languageCode, String mode);
}
