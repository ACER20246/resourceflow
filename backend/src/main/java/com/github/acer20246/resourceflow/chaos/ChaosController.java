package com.github.acer20246.resourceflow.chaos;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@Profile("chaos")
@RequestMapping("/api/chaos")
@RequiredArgsConstructor
public class ChaosController {
    private final ChaosManager chaosManager;
    @PostMapping("/enable")
    public void enableChaos(@RequestParam String scenario) {
        chaosManager.enable(scenario);
    }
    @PostMapping("/disable")
    public void disableChaos(@RequestParam String scenario) {
        chaosManager.disable(scenario);
    }
    @PostMapping("/reset")
    public void resetChaos() {
        chaosManager.reset();
    }
    @GetMapping("/status")
    public Map<String, Boolean> status() {
        return chaosManager.status();
    }
}
