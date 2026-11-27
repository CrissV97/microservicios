import com.sun.net.httpserver.*;
import com.google.gson.Gson;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.time.Instant;
import java.util.*;

public class AuthApi {
 static final String DB="/data/auth.db"; static final Gson gson=new Gson();
 static Connection db() throws SQLException { return DriverManager.getConnection("jdbc:sqlite:"+DB); }
 static void out(HttpExchange e,int code,Object obj)throws Exception{
  byte[] b=gson.toJson(obj).getBytes(StandardCharsets.UTF_8);
  e.getResponseHeaders().set("Content-Type","application/json");
  e.getResponseHeaders().set("Access-Control-Allow-Origin","*");
  e.sendResponseHeaders(code,b.length); e.getResponseBody().write(b); e.close();
 }
 static Map data(HttpExchange e)throws Exception{return gson.fromJson(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8),Map.class);}
 static String hash(String s)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}
 static void handle(HttpExchange e)throws Exception{
  String p=e.getRequestURI().getPath(),m=e.getRequestMethod();
  if(m.equals("OPTIONS")){e.getResponseHeaders().set("Access-Control-Allow-Headers","Content-Type");e.sendResponseHeaders(204,-1);e.close();return;}
  if(p.equals("/health")){out(e,200,Map.of("service","auth-api","status","ok"));return;}
  if(p.equals("/register")&&m.equals("POST")){
   Map d=data(e);
   try(Connection c=db();PreparedStatement q=c.prepareStatement("INSERT INTO auth_users(username,password_hash) VALUES(?,?)")){
    q.setString(1,(String)d.get("username"));q.setString(2,hash((String)d.get("password")));q.executeUpdate();
    out(e,201,Map.of("message","Usuario registrado"));return;
   }catch(SQLException x){out(e,409,Map.of("error","Usuario ya existe"));return;}
  }
  if(p.equals("/login")&&m.equals("POST")){
   Map d=data(e);String user=(String)d.get("username"),pass=(String)d.get("password");
   try(Connection c=db();PreparedStatement q=c.prepareStatement("SELECT password_hash FROM auth_users WHERE username=?")){
    q.setString(1,user);try(ResultSet r=q.executeQuery()){
     if(!r.next()||!r.getString(1).equals(hash(pass))){out(e,401,Map.of("authenticated",false));return;}
    }
    String token=UUID.randomUUID().toString();
    try(PreparedStatement s=c.prepareStatement("INSERT INTO sessions(token,username,created_at) VALUES(?,?,?)")){
     s.setString(1,token);s.setString(2,user);s.setString(3,Instant.now().toString());s.executeUpdate();
    }
    out(e,200,Map.of("authenticated",true,"token",token));return;
   }
  }
  if(p.startsWith("/sessions/")&&m.equals("GET")){
   String token=p.substring(10);
   try(Connection c=db();PreparedStatement q=c.prepareStatement("SELECT username,created_at FROM sessions WHERE token=?")){
    q.setString(1,token);try(ResultSet r=q.executeQuery()){
     if(!r.next()){out(e,404,Map.of("valid",false));return;}
     out(e,200,Map.of("valid",true,"username",r.getString(1),"created_at",r.getString(2)));return;
    }
   }
  }
  out(e,404,Map.of("error","No encontrado"));
 }
 public static void main(String[] args)throws Exception{
  java.nio.file.Files.createDirectories(java.nio.file.Path.of("/data"));
  try(Connection c=db();Statement s=c.createStatement()){
   s.execute("CREATE TABLE IF NOT EXISTS auth_users(id INTEGER PRIMARY KEY,username TEXT UNIQUE,password_hash TEXT)");
   s.execute("CREATE TABLE IF NOT EXISTS sessions(id INTEGER PRIMARY KEY,token TEXT UNIQUE,username TEXT,created_at TEXT)");
  }
  HttpServer server=HttpServer.create(new InetSocketAddress("0.0.0.0",8001),0);
  server.createContext("/",e->{try{handle(e);}catch(Exception x){try{out(e,400,Map.of("error","Solicitud inválida"));}catch(Exception ignored){}}});
  server.start();System.out.println("Auth API en 8001");
 }
}
