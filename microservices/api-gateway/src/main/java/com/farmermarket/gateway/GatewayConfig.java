package com.farmermarket.gateway;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;
import java.util.Date;
@Configuration
@EnableWebFluxSecurity
public class GatewayConfig {
 @Value("${jwt.secret}") private String secret;
 @Value("${services.auth}") private String auth;
 @Value("${services.crop}") private String crop;
 @Value("${services.order}") private String order;
 @Value("${services.ml}") private String ml;
 @Bean SecurityWebFilterChain security(ServerHttpSecurity http) {
   return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
      .authorizeExchange(ex -> ex.anyExchange().permitAll()).build();
 }
 @Bean WebFilter authFilter() {
  return (exchange, chain) -> {
   var original=exchange.getRequest();
   var path=original.getURI().getPath();
   boolean open=path.equals("/auth/register")||path.equals("/auth/login")||
      (original.getMethod().name().equals("GET")&&(path.equals("/crops")||path.startsWith("/crops/")));
   ServerHttpRequest.Builder builder=original.mutate().headers(h->{h.remove("X-User-Id");h.remove("X-User-Role");});
   if(!open) {
    try {
     String bearer=original.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
     if(bearer==null||!bearer.startsWith("Bearer "))throw new IllegalArgumentException();
     SignedJWT jwt=SignedJWT.parse(bearer.substring(7));
     if(!jwt.getHeader().getAlgorithm().equals(JWSAlgorithm.HS256)||
       !jwt.verify(new MACVerifier(secret.getBytes(StandardCharsets.UTF_8)))||
       jwt.getJWTClaimsSet().getExpirationTime()==null||
       !jwt.getJWTClaimsSet().getExpirationTime().after(new Date()))throw new IllegalArgumentException();
     var claims=jwt.getJWTClaimsSet();
     String id=claims.getSubject(),role=claims.getStringClaim("role");
     if(id==null||role==null)throw new IllegalArgumentException();
     if(original.getMethod().name().equals("POST")&&path.equals("/crops")&&!"FARMER".equals(role))
       return error(exchange,HttpStatus.FORBIDDEN);
     if(original.getMethod().name().equals("POST")&&path.equals("/orders")&&!"CONSUMER".equals(role))
       return error(exchange,HttpStatus.FORBIDDEN);
     builder.header("X-User-Id",id).header("X-User-Role",role);
    }catch(Exception ex){return error(exchange,HttpStatus.UNAUTHORIZED);}
   }
   var request=builder.build();
   String base, forwardPath=path;
   if(path.startsWith("/auth/"))base=auth;
   else if(path.equals("/crops")||path.startsWith("/crops/"))base=crop;
   else if(path.equals("/orders")||path.startsWith("/orders/"))base=order;
   else if(path.startsWith("/prediction/")){base=ml;forwardPath=path.substring("/prediction".length());}
   else return error(exchange,HttpStatus.NOT_FOUND);
   var uri=org.springframework.web.util.UriComponentsBuilder.fromUriString(base)
     .path(forwardPath).query(request.getURI().getRawQuery()).build(true).toUri();
   var cr=org.springframework.web.reactive.function.client.ClientRequest
     .create(request.getMethod(),uri)
     .headers(h->{h.addAll(request.getHeaders());h.remove(HttpHeaders.HOST);})
     .body((output,context)->output.writeWith(request.getBody())).build();
   return org.springframework.web.reactive.function.client.ExchangeFunctions
     .create(new org.springframework.http.client.reactive.ReactorClientHttpConnector())
     .exchange(cr).flatMap(response->{
       exchange.getResponse().setStatusCode(response.statusCode());
       response.headers().asHttpHeaders().forEach((k,v)->{
         if(!k.equalsIgnoreCase("transfer-encoding")&&!k.equalsIgnoreCase("connection"))
          exchange.getResponse().getHeaders().put(k,v);
       });
       return exchange.getResponse().writeWith(response.bodyToFlux(org.springframework.core.io.buffer.DataBuffer.class));
     }).onErrorResume(ex->error(exchange,HttpStatus.BAD_GATEWAY));
  };
 }
 private Mono<Void> error(org.springframework.web.server.ServerWebExchange ex,HttpStatus status){
  ex.getResponse().setStatusCode(status);return ex.getResponse().setComplete();
 }
}
