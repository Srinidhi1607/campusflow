package com.campusflow;
import jakarta.validation.constraints.*;
import java.time.*;
public class Requests {
 public record Login(@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(max=72) String password){}
 public record Register(@NotBlank @Size(max=100) String name,@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(min=12,max=72) String password){}
 public record Recruiter(@NotBlank @Size(max=100)String name,@NotBlank @Email @Size(max=254)String email,@NotBlank @Size(min=12,max=72)String password,@NotBlank @Size(max=100)String company){}
 public record Profile(@NotBlank @Size(max=100)String name,@NotBlank @Pattern(regexp="CSE|IT|ECE|EEE|MECH|CIVIL|MBA|OTHER")String department,@DecimalMin("0") @DecimalMax("10")double cgpa,@Min(2020) @Max(2100)int graduationYear,@Min(0) @Max(50)int backlogs,@NotNull @Size(max=500)String skills,@NotNull @Size(max=1500)String bio,@NotNull @Size(max=1000)String resumeUrl){}
 public record Opportunity(@NotBlank @Size(max=120)String title,@NotBlank @Size(max=100)String company,@NotBlank @Size(max=100)String location,@NotNull @Pattern(regexp="INTERNSHIP|FULL_TIME")String kind,@NotNull @Pattern(regexp="REMOTE|HYBRID|ON_SITE")String workMode,@NotBlank @Size(max=100)String compensation,@NotBlank @Size(max=6000)String description,@NotBlank @Size(max=500)String skills,@DecimalMin("0") @DecimalMax("10")double minCgpa,@Min(0) @Max(50)int maxBacklogs,@NotBlank @Size(max=500)String departments,@Min(2020) @Max(2100)int graduationYear,@NotNull @FutureOrPresent LocalDate deadline){}
 public record Apply(@NotNull @Size(max=2000)String coverNote){}
 public record Stage(@NotBlank @Size(max=20)String status,@NotNull @Size(max=1000)String note){}
 public record Schedule(@NotNull @Future OffsetDateTime startsAt,@NotNull @Future OffsetDateTime endsAt,@NotBlank @Size(max=1000)String location,@NotNull @Size(max=1000)String note){}
 public record Password(@NotBlank @Size(max=72)String currentPassword,@NotBlank @Size(min=12,max=72)String newPassword){}
}
