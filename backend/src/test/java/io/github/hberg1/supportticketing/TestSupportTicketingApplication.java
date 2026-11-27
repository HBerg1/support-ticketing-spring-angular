package io.github.hberg1.supportticketing;

import org.springframework.boot.SpringApplication;

public class TestSupportTicketingApplication {

    public static void main(String[] args) {
        SpringApplication.from(SupportTicketingApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
