package com.farmermarket.auth;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.jpa.repository.JpaRepository;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Entity @Table(name="market_users",uniqueConstraints=@UniqueConstraint(columnNames="email"))
class MarketUser {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public String name;
 @Column(nullable=false) public String email;
 @Column(nullable=false) public String passwordHash;
 @Column(nullable=false) public String role;
}
interface UserRepo extends JpaRepository<MarketUser,Long> {Optional<MarketUser> findByEmail(String email);}
record RegisterRequest(@NotBlank String name,@Email @NotBlank String email,
                       @NotBlank @Size(min=8) String password,@NotBlank String role){}
record LoginRequest(@Email @NotBlank String email,@NotBlank String password){}
record TokenResponse(String token,String role,Long userId){}
@RestController @RequestMapping("/auth")
public class AuthController {
 private final UserRepo repo;
 private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
 @Value("${jwt.secret}") private String secret;
 public AuthController(UserRepo repo){this.repo=repo;}
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
 public TokenResponse register(@Valid @RequestBody RegisterRequest request)throws Exception {
   var role=request.role().toUpperCase(Locale.ROOT);
   if(!Set.of("FARMER","CONSUMER").contains(role))
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Role must be FARMER or CONSUMER");
   var email=request.email().toLowerCase(Locale.ROOT).trim();
   if(repo.findByEmail(email).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"Email exists");
   var user=new MarketUser();user.name=request.name();user.email=email;
   user.passwordHash=encoder.encode(request.password());user.role=role;
   try{user=repo.saveAndFlush(user);}
   catch(DataIntegrityViolationException ex){throw new ResponseStatusException(HttpStatus.CONFLICT,"Email exists");}
   return token(user);
 }
 @PostMapping("/login")
 public TokenResponse login(@Valid @RequestBody LoginRequest req)throws Exception {
   var user=repo.findByEmail(req.email().toLowerCase(Locale.ROOT).trim())
     .orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials"));
   if(!encoder.matches(req.password(),user.passwordHash))
     throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
   return token(user);
 }
 private TokenResponse token(MarketUser user)throws Exception {
   var claims=new JWTClaimsSet.Builder().subject(user.id.toString()).claim("role",user.role)
     .issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis()+3600000)).build();
   var jwt=new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),claims);
   jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
   return new TokenResponse(jwt.serialize(),user.role,user.id);
 }
}