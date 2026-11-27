package main
import("database/sql";"encoding/json";"log";"net/http";"os";"strconv";"strings";_ "modernc.org/sqlite")
var db *sql.DB
type Order struct{ID int `json:"id"`;Customer string `json:"customer"`;Total float64 `json:"total"`;Status string `json:"status"`}
func send(w http.ResponseWriter,c int,v any){w.Header().Set("Content-Type","application/json");w.Header().Set("Access-Control-Allow-Origin","*");w.WriteHeader(c);json.NewEncoder(w).Encode(v)}
func api(w http.ResponseWriter,r *http.Request){
 p:=strings.Trim(r.URL.Path,"/")
 if p=="health"{send(w,200,map[string]string{"service":"orders-api","status":"ok"});return}
 if p=="orders"&&r.Method=="POST"{var o Order;if json.NewDecoder(r.Body).Decode(&o)!=nil||o.Customer==""{send(w,400,map[string]string{"error":"Datos inválidos"});return};if o.Status==""{o.Status="pending"};x,e:=db.Exec("INSERT INTO orders(customer,total,status) VALUES(?,?,?)",o.Customer,o.Total,o.Status);if e!=nil{send(w,500,map[string]string{"error":"Error DB"});return};id,_:=x.LastInsertId();o.ID=int(id);send(w,201,o);return}
 if p=="orders"&&r.Method=="GET"{rows,_:=db.Query("SELECT id,customer,total,status FROM orders ORDER BY id");defer rows.Close();a:=[]Order{};for rows.Next(){var o Order;rows.Scan(&o.ID,&o.Customer,&o.Total,&o.Status);a=append(a,o)};send(w,200,a);return}
 parts:=strings.Split(p,"/");if len(parts)==2&&parts[0]=="orders"{id,e:=strconv.Atoi(parts[1]);if e!=nil{send(w,400,map[string]string{"error":"ID inválido"});return}
 if r.Method=="GET"{var o Order;e=db.QueryRow("SELECT id,customer,total,status FROM orders WHERE id=?",id).Scan(&o.ID,&o.Customer,&o.Total,&o.Status);if e==sql.ErrNoRows{send(w,404,map[string]string{"error":"No encontrado"})}else{send(w,200,o)};return}
 if r.Method=="PUT"{var d struct{Status string `json:"status"`};json.NewDecoder(r.Body).Decode(&d);x,_:=db.Exec("UPDATE orders SET status=? WHERE id=?",d.Status,id);n,_:=x.RowsAffected();if n==0{send(w,404,map[string]string{"error":"No encontrado"})}else{send(w,200,map[string]any{"id":id,"status":d.Status})};return}
 if r.Method=="DELETE"{x,_:=db.Exec("DELETE FROM orders WHERE id=?",id);n,_:=x.RowsAffected();if n==0{send(w,404,map[string]string{"error":"No encontrado"})}else{send(w,200,map[string]string{"message":"Pedido eliminado"})};return}}
 send(w,404,map[string]string{"error":"No encontrado"})
}
func main(){os.MkdirAll("/data",0755);path:=os.Getenv("DB_PATH");if path==""{path="/data/orders.db"};var e error;db,e=sql.Open("sqlite",path);if e!=nil{log.Fatal(e)};_,e=db.Exec("CREATE TABLE IF NOT EXISTS orders(id INTEGER PRIMARY KEY AUTOINCREMENT,customer TEXT,total REAL,status TEXT)");if e!=nil{log.Fatal(e)};http.HandleFunc("/",api);log.Fatal(http.ListenAndServe(":8002",nil))}
