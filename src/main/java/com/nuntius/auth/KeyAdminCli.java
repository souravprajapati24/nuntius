package com.nuntius.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.cli.command")
public class KeyAdminCli implements CommandLineRunner {

    private final KeyAdminService service;
    private final String command;
    private final String clientName;

    public KeyAdminCli(
            KeyAdminService service,
            @Value("${app.cli.command}") String command,
            @Value("${app.cli.client-name:}") String clientName) {
        this.service = service;
        this.command = command;
        this.clientName = clientName;
    }

    @Override
    public void run(String... args) {
        try {
            IssuedKey issued = switch (command) {
                case "create-client" -> service.createClient(clientName);
                case "create-operator" -> service.createOperatorKey();
                case "rotate-client" -> service.rotateClientKey(clientName);
                case "rotate-operator" -> service.rotateOperatorKey();
                default -> throw new IllegalArgumentException("Unknown command '" + command + "'.");
            };
            print(issued);
        } catch (RuntimeException e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void print(IssuedKey key) {
        System.out.println("==============================================================");
        System.out.println("API key issued. It is shown ONCE and cannot be recovered.");
        System.out.println("  role:    " + key.role());
        if (key.clientName() != null) {
            System.out.println("  client:  " + key.clientName() + " (" + key.clientId() + ")");
        }
        System.out.println("  prefix:  " + key.keyPrefix());
        System.out.println("  api key: " + key.apiKey());
        System.out.println("==============================================================");
    }
}