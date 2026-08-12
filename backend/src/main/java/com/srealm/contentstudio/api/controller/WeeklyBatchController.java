package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.CreateWeeklyBatchRequest;
import com.srealm.contentstudio.api.dto.WeeklyBatchReorderRequest;
import com.srealm.contentstudio.api.dto.WeeklyBatchResponse;
import com.srealm.contentstudio.service.WeeklyBatchProcessor;
import com.srealm.contentstudio.service.WeeklyBatchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weekly-batches")
public class WeeklyBatchController {
  private final WeeklyBatchService service;
  private final WeeklyBatchProcessor processor;
  public WeeklyBatchController(WeeklyBatchService service, WeeklyBatchProcessor processor) { this.service = service; this.processor = processor; }
  @GetMapping public List<WeeklyBatchResponse> list() { return service.list(); }
  @GetMapping("/{id}") public WeeklyBatchResponse get(@PathVariable Long id) { return service.get(id); }
  @PostMapping public ResponseEntity<WeeklyBatchResponse> create(@Valid @RequestBody CreateWeeklyBatchRequest request) { return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request)); }
  @PutMapping("/{id}/reorder") public WeeklyBatchResponse reorder(@PathVariable Long id, @Valid @RequestBody WeeklyBatchReorderRequest request) { return service.reorder(id, request); }
  @PostMapping("/{id}/start") public ResponseEntity<WeeklyBatchResponse> start(@PathVariable Long id) { WeeklyBatchResponse response = service.queueForStart(id); processor.submit(id); return ResponseEntity.accepted().body(response); }
  @PostMapping("/{id}/cancel") public WeeklyBatchResponse cancel(@PathVariable Long id) { return service.cancel(id); }
  @PostMapping("/{id}/retry-failed") public ResponseEntity<WeeklyBatchResponse> retryFailed(@PathVariable Long id) { WeeklyBatchResponse response = service.retryFailed(id); processor.submit(id); return ResponseEntity.accepted().body(response); }
  @PostMapping("/{id}/items/{itemId}/retry") public ResponseEntity<WeeklyBatchResponse> retryOne(@PathVariable Long id, @PathVariable Long itemId) { WeeklyBatchResponse response = service.retryOne(id, itemId); processor.submit(id); return ResponseEntity.accepted().body(response); }
}
