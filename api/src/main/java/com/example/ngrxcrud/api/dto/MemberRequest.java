package com.example.ngrxcrud.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class MemberRequest {
    @NotBlank(message = "Full name is required")
    private String fullName;

    private String email;
    private String phone;
    private Long birthDate;
    private Boolean isMale;
    private Integer memberType;
    private Integer membershipStatus;
    private UUID branchId;
    private Long registrationDate;
    private String motherName;
    private String telephone;
    private String homePhoneNumber;
    private String address;
    private UUID stateId;
    private UUID subcity;
    private String woreda;
    private String houseNo;
    private String kebele;
    private String jobField;
    private String workAddress;
    private String faydaIdNo;
    private String idNo;
    private UUID educationId;
    private Integer monthlyIncome;
}
