package com.example.ngrxcrud.api.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "members")
@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString(exclude = {"beneficiaries", "referrals"})
public class Member {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "id_number")
    @JsonProperty("memberid")
    @JsonAlias({"idNumbe", "idNumber"})
    private String idNumber;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String email;
    private String phone;

    @Column(name = "birth_date")
    private Long birthDate;

    @Column(name = "is_male")
    @JsonProperty("is_male")
    @JsonAlias({"isMale"})
    private Boolean isMale;

    @Column(name = "member_type")
    @JsonProperty("member_type")
    @JsonAlias({"memberType"})
    private Integer memberType;

    @Column(name = "membership_status")
    @JsonProperty("membershipStatus")
    @JsonAlias({"membersipStatus", "membership_status"})
    private Integer membershipStatus;

    @Column(name = "branch_id")
    @JsonProperty("branch_id")
    @JsonAlias({"branchId"})
    private UUID branchId;

    @Column(name = "registration_date")
    @JsonProperty("registrationDate")
    @JsonAlias({"reg_date", "membership_date"})
    private Long registrationDate;

    private String mother_name;
    private String telephone;
    private String home_phone_number;
    private String address;
    private Long membership_date;
    private Long reg_date;
    private UUID state_id;
    private UUID subcity;
    private String woreda;
    private String house_no;
    private String kebele;
    private String job_field;
    private String work_address;
    private String fayda_id_no;
    private String id_no;
    private UUID education_id;
    private Boolean is_company;
    private Boolean is_employee;
    private Boolean is_member;
    private UUID parent_id;
    private Integer family_size;
    private Integer age;
    private String nationality;
    private String immediate_contact_full_name;
    private String immediate_contact_firstname;
    private String immediate_contact_middlename;
    private String immediate_contact_lastname;
    private String immediate_contact_phone;
    private String immediate_contact_subcity;
    private String immediate_contact_region;
    private String immediate_contact_email;
    private String immediate_contact_house_no;
    private String immediate_contact_woreda;
    private Integer status;
    private String reason;
    private Integer monthly_income;
    private String saving_book_no;
    private Integer membership_type;
    private Integer marital_status;
    private String login_id;
    private UUID referral;

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonProperty("beneficiaries")
    private List<MemberBeneficiary> beneficiaries = new ArrayList<>();

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonProperty("referal_members")
    private List<MemberReferral> referrals = new ArrayList<>();

    // Backward compatibility helper methods
    public String getIdNumbe() {
        return idNumber;
    }

    public void setIdNumbe(String idNumbe) {
        this.idNumber = idNumbe;
    }

    public Integer getMembersipStatus() {
        return membershipStatus;
    }

    public void setMembersipStatus(Integer membersipStatus) {
        this.membershipStatus = membersipStatus;
    }
}
