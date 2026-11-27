import sqlite3, os, hashlib
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, EmailStr

DB = os.getenv("DB_PATH", "/data/users.db")
os.makedirs("/data", exist_ok=True)
app = FastAPI(title="Users API")

def conn():
    c = sqlite3.connect(DB)
    c.row_factory = sqlite3.Row
    return c

@app.on_event("startup")
def init():
    with conn() as c:
        c.execute("CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,email TEXT UNIQUE NOT NULL,password TEXT NOT NULL)")

class NewUser(BaseModel):
    name: str
    email: EmailStr
    password: str
class UserUpdate(BaseModel):
    name: str
    email: EmailStr

@app.get("/health")
def health(): return {"service":"users-api","status":"ok"}

@app.post("/users", status_code=201)
def create(u: NewUser):
    try:
        with conn() as c:
            cur=c.execute("INSERT INTO users(name,email,password) VALUES(?,?,?)",(u.name,u.email,hashlib.sha256(u.password.encode()).hexdigest()))
            return {"id":cur.lastrowid,"name":u.name,"email":u.email}
    except sqlite3.IntegrityError: raise HTTPException(409,"Correo ya registrado")

@app.get("/users")
def all_users():
    with conn() as c: return [dict(x) for x in c.execute("SELECT id,name,email FROM users ORDER BY id")]

@app.get("/users/{uid}")
def one(uid:int):
    with conn() as c: row=c.execute("SELECT id,name,email FROM users WHERE id=?",(uid,)).fetchone()
    if not row: raise HTTPException(404,"Usuario no encontrado")
    return dict(row)

@app.put("/users/{uid}")
def update(uid:int,u:UserUpdate):
    with conn() as c: cur=c.execute("UPDATE users SET name=?,email=? WHERE id=?",(u.name,u.email,uid))
    if not cur.rowcount: raise HTTPException(404,"Usuario no encontrado")
    return {"id":uid,"name":u.name,"email":u.email}

@app.delete("/users/{uid}")
def delete(uid:int):
    with conn() as c: cur=c.execute("DELETE FROM users WHERE id=?",(uid,))
    if not cur.rowcount: raise HTTPException(404,"Usuario no encontrado")
    return {"message":"Usuario eliminado"}
