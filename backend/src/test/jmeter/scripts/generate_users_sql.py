from pathlib import Path

PASSWORD_HASH = "{bcrypt}$2a$10$ESIS9t.zjoq2hkQF7Vf0peexcavs0QX4DZ/21bw13PjVdvYAzxqh6"

COUNT = 100
OUT_FILE = Path("load_users.sql")

rows = []
for i in range(1, COUNT + 1):
    student_no = f"LOAD{i:06d}"                 
    username = f"load_u{i}"                      
    phone = f"1990000{i:04d}"                 
    email = f"load_u{i}@loadtest.local"         
    rows.append(
        f"('{student_no}', '{username}', '{phone}', '{email}', "
        f"'{PASSWORD_HASH}', 'USER', 'ENABLED', 0)"
    )

sql = (
    "SET NAMES utf8mb4;\n"
    "INSERT IGNORE INTO `user` "
    "(`student_number`, `username`, `phone`, `email`, `password`, `role`, `status`, `token_version`) VALUES\n"
    + ",\n".join(rows)
    + ";\n"
)

OUT_FILE.write_text(sql, encoding="utf-8")
print(f"Generated {OUT_FILE.resolve()} ({COUNT} users, password=123456)")