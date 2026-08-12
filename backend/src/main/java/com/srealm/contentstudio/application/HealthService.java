package com.srealm.contentstudio.application;

import com.srealm.contentstudio.api.dto.HealthResponse;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

  public HealthResponse getHealth() {
    return new HealthResponse("ok", "S-Realm Content Studio backend is running");
  }
}

