/**
 * File: UngDungThanhToan.java
 * Muc dich: Diem khoi chay chinh (main) cho dich vu thanh toan gia lap (payment-service).
 * Chuc nang: Khoi dong Spring Boot, thiet lap gio UTC va nap cac bean.
 */
package com.sportbooking.paymentservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class UngDungThanhToan {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(UngDungThanhToan.class, args);
    }
}
