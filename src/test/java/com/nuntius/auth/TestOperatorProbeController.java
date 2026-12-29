package com.nuntius.auth;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class TestOperatorProbeController {

    @GetMapping("/_probe")
    @RequiredRole(Role.OPERATOR)
    public String probe() {
        return "ok";
    }
}