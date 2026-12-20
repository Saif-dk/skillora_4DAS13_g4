package tn.esprit.examen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;


@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients // active les clients Feign (communication synchrone)
public class ExamenApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExamenApplication.class, args);
    }
}