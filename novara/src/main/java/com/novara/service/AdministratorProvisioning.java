package com.novara.service;

import com.novara.dto.RegistrationRequest;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Profile("!test")
public class AdministratorProvisioning implements ApplicationRunner {
    private final RegistrationService registration;

    public AdministratorProvisioning(RegistrationService registration) {
        this.registration = registration;
    }

    @Override
    public void run(ApplicationArguments args) {
        provision(System.getenv());
    }

    void provision(Map<String, String> environment) {
        if (!"true".equals(environment.get("NOVARA_PROVISION_ADMIN"))) {
            return;
        }
        var request = new RegistrationRequest(environment.get("NOVARA_ADMIN_EMAIL"),
                environment.get("NOVARA_ADMIN_DISPLAY_NAME"), environment.get("NOVARA_ADMIN_PASSWORD"));
        if (registration.provisionAdministrator(request) != RegistrationService.Result.CREATED) {
            throw new IllegalStateException("Administrator provisioning refused. Check configuration and account availability.");
        }
    }
}
