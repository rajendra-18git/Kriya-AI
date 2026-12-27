package ai.taskpilot.language;

import ai.taskpilot.exception.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/languages")
@Tag(name = "Languages", description = "Centralized pan-Indian language capability registry for Sarvam AI models")
public class LanguageController {

    private final LanguageRegistry languageRegistry;

    public LanguageController(LanguageRegistry languageRegistry) {
        this.languageRegistry = languageRegistry;
    }

    @GetMapping
    @Operation(summary = "List all languages and per-model Sarvam capability flags")
    public ResponseEntity<List<LanguageCapability>> listAll() {
        return ResponseEntity.ok(languageRegistry.listAll());
    }

    @GetMapping("/{code}")
    @Operation(summary = "Get capability details for a single language code")
    public ResponseEntity<LanguageCapability> getByCode(@PathVariable String code) {
        return ResponseEntity.ok(
                languageRegistry.findByCode(code)
                        .orElseThrow(() -> ApiException.notFound("Unsupported language code: " + code))
        );
    }
}
