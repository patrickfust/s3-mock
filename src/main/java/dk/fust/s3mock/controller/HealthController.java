package dk.fust.s3mock.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/")
public class HealthController {

  @GetMapping("health")
  public ResponseEntity<Map<String, String>> health() {
    Map<String, String> response = new HashMap<>();
    response.put("status", "UP");
    return ResponseEntity.ok(response);
  }

  @GetMapping("ready")
  public ResponseEntity<Map<String, Object>> ready() {
    Map<String, Object> response = new HashMap<>();
    response.put("status", "UP");
    Map<String, String> details = new HashMap<>();
    details.put("message", "Application is ready to accept requests");
    response.put("details", details);
    return ResponseEntity.ok(response);
  }
}
