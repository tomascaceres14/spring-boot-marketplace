package com.tomasdev.localmarket.users;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Document(collection = "users")
public class User {

    public static final int ACTIVE = 1;
    public static final int BLOCKED = 10;

    @Id
    private String id;
    @Indexed(unique = true)
    private String email;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
    private Integer status;
    private String role;
    private Address address;
    private String firstName;
    private String lastName;
    private String username;
    private String phoneNumber;
    private String cartId;
    private String shopId;
    // Los tokens llevan la versión con la que se emitieron: al cambiarla dejan de valer todos los anteriores
    @JsonIgnore
    private int tokenVersion;

    public boolean hasActiveStatus() {
        return status != null && status == ACTIVE;
    }

}

