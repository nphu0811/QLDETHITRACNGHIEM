"""Read-only SQL Server export; preserve existing login/certificate bootstrap."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re
import subprocess


def query(database: str, sql: str) -> list[dict]:
    command = ["sqlcmd", "-S", r"lpc:.\SQLEXPRESS", "-E", "-C", "-b", "-l", "5", "-t", "30",
               "-d", database, "-y", "0", "-w", "65535", "-u", "-Q", "SET NOCOUNT ON; " + sql + " FOR JSON PATH, INCLUDE_NULL_VALUES;"]
    result = subprocess.run(command, capture_output=True, check=True, timeout=40)
    if not result.stdout.strip():
        return []
    for encoding in ("utf-16-le", "utf-8-sig"):
        try:
            text = result.stdout.decode(encoding)
            start = text.find("[{")
            if start >= 0:
                return json.JSONDecoder().raw_decode("".join(text[start:].splitlines()))[0]
            if "[]" in text:
                return []
        except (UnicodeError, json.JSONDecodeError):
            continue
    raise RuntimeError("Cannot decode SQL JSON output")


def ident(value: str) -> str:
    return "[" + value.replace("]", "]]") + "]"


def literal(value, kind: str) -> str:
    if value is None:
        return "NULL"
    if kind in ("binary", "varbinary", "image", "timestamp"):
        return value
    if kind in ("int", "bigint", "smallint", "tinyint", "decimal", "numeric", "money", "smallmoney", "float", "real", "bit"):
        return str(int(value)) if isinstance(value, bool) else str(value)
    return "N'" + str(value).replace("'", "''") + "'"


def export(database: str, output: Path) -> None:
    template = Path("sql/THITRACNGHIEM-full.sql").read_text(encoding="utf-8-sig")
    prefix = template[template.index("-- ========== 01."):template.index("-- ========== 06.")]
    signatures = template[template.index("-- ========== 12."):template.index("-- ========== 14.")]
    views = template[template.index("-- ========== 10."):template.index("-- ========== 11.")]
    # The local template may predate the split of the management procedures.
    # Keep its login bootstrap, but export teacher procedure grants from this database.
    signatures = re.sub(r"(?im)^GRANT EXECUTE ON OBJECT::\[dbo\]\.\[SP_\w+\] TO \[GiaoVien\];\s*GO\s*", "", signatures)
    teacher_procs = query(database, """SELECT p.name FROM sys.procedures p
        JOIN sys.database_permissions g ON g.major_id=p.object_id AND g.class=1
        WHERE g.grantee_principal_id=USER_ID('GiaoVien') AND g.permission_name='EXECUTE'
        AND g.state='G' AND p.schema_id=SCHEMA_ID('dbo') AND p.name LIKE 'SP[_]%' ORDER BY p.name""")
    if not query(database, """SELECT c.name FROM sys.table_types t
        JOIN sys.columns c ON c.object_id=t.type_table_object_id
        WHERE t.user_type_id=TYPE_ID('dbo.DongMonHocChoGhi') AND c.name='TENCU'"""):
        prefix = re.sub(r"(?m)^[ \t]*\[TENCU\].*\n", "", prefix)
    parts = ["""/* THITRACNGHIEM - schema, dữ liệu và SP đồng bộ từ SQL Server.
Chỉ chạy để tạo database MỚI; script dừng nếu THITRACNGHIEM đã tồn tại.
Database đã tách bảng: chạy migrations/20261204-tiep-tuc-bai-thi-qua-ngay.sql.
Schema cũ hơn: chạy migrations/20261204-dong-bo-bai-thi.sql trước bản qua-ngay.
Thời gian thi lưu tổng mili giây; bài dở được tiếp tục qua ngày, không có PHIEN/CAPNHATCUOI.
Login/certificate bootstrap được giữ từ bản xuất trước; phần còn lại xuất trực tiếp từ DB.
Trên server mới, cài helper master/msdb và chạy các migration theo README.md.
*/""", prefix, "-- ========== 06. CAU TRUC BANG =========="]

    def emit(sql: str) -> None:
        parts.append(sql.strip() + "\nGO\n")

    tables = query(database, "SELECT object_id,name FROM sys.tables WHERE schema_id=SCHEMA_ID(N'dbo') ORDER BY name")
    columns = query(database, """SELECT c.object_id,c.column_id,c.name,TYPE_NAME(c.user_type_id) AS kind,c.max_length,c.precision,c.scale,
        c.is_nullable,c.is_identity,CONVERT(varchar(40),ic.seed_value) AS seed,CONVERT(varchar(40),ic.increment_value) AS increment_value,
        dc.name AS default_name,dc.definition AS default_definition
        FROM sys.columns c JOIN sys.tables t ON t.object_id=c.object_id
        LEFT JOIN sys.identity_columns ic ON ic.object_id=c.object_id AND ic.column_id=c.column_id
        LEFT JOIN sys.default_constraints dc ON dc.object_id=c.default_object_id
        WHERE t.schema_id=SCHEMA_ID(N'dbo') ORDER BY c.object_id,c.column_id""")
    checks = query(database, "SELECT parent_object_id,name,definition,is_disabled,is_not_trusted FROM sys.check_constraints")
    indexes = query(database, """SELECT i.object_id,i.index_id,i.name,i.is_unique,i.is_primary_key,i.is_unique_constraint,i.type_desc,i.filter_definition,
        c.name AS column_name,ic.key_ordinal,ic.is_descending_key,ic.is_included_column
        FROM sys.indexes i JOIN sys.index_columns ic ON ic.object_id=i.object_id AND ic.index_id=i.index_id
        JOIN sys.columns c ON c.object_id=ic.object_id AND c.column_id=ic.column_id
        JOIN sys.tables t ON t.object_id=i.object_id WHERE i.index_id>0 AND t.schema_id=SCHEMA_ID(N'dbo')
        ORDER BY i.object_id,i.index_id,ic.key_ordinal,ic.index_column_id""")
    table_columns = {}
    for table in tables:
        cols = [c for c in columns if c["object_id"] == table["object_id"]]
        table_columns[table["name"]] = cols
        definitions = []
        for col in cols:
            kind = col["kind"]
            if kind in ("nchar", "nvarchar", "char", "varchar", "binary", "varbinary"):
                length = col["max_length"]
                size = "max" if length == -1 else str(length // 2 if kind.startswith("n") else length)
                kind += "(" + size + ")"
            elif kind in ("datetime2", "time", "datetimeoffset"):
                kind += "(" + str(col["scale"]) + ")"
            elif kind in ("decimal", "numeric"):
                kind += "(" + str(col["precision"]) + "," + str(col["scale"]) + ")"
            definition = ident(col["name"]) + " " + kind
            if col["is_identity"]:
                definition += " IDENTITY(" + col["seed"] + "," + col["increment_value"] + ")"
            definition += " NULL" if col["is_nullable"] else " NOT NULL"
            if col["default_name"]:
                definition += " CONSTRAINT " + ident(col["default_name"]) + " DEFAULT " + col["default_definition"]
            definitions.append("    " + definition)
        emit("CREATE TABLE dbo." + ident(table["name"]) + " (\n" + ",\n".join(definitions) + "\n);")
        rows = [i for i in indexes if i["object_id"] == table["object_id"]]
        for index_id in sorted({i["index_id"] for i in rows}):
            group = [i for i in rows if i["index_id"] == index_id]
            index = group[0]
            keys = ", ".join(ident(i["column_name"]) + (" DESC" if i["is_descending_key"] else " ASC")
                             for i in group if not i["is_included_column"])
            if index["is_primary_key"] or index["is_unique_constraint"]:
                emit("ALTER TABLE dbo." + ident(table["name"]) + " ADD CONSTRAINT " + ident(index["name"])
                     + (" PRIMARY KEY " if index["is_primary_key"] else " UNIQUE ") + index["type_desc"] + " (" + keys + ");")
            else:
                included = ", ".join(ident(i["column_name"]) for i in group if i["is_included_column"])
                emit("CREATE " + ("UNIQUE " if index["is_unique"] else "") + index["type_desc"] + " INDEX "
                     + ident(index["name"]) + " ON dbo." + ident(table["name"]) + " (" + keys + ")"
                     + (" INCLUDE (" + included + ")" if included else "")
                     + (" WHERE " + index["filter_definition"] if index["filter_definition"] else "") + ";")
        for constraint in [c for c in checks if c["parent_object_id"] == table["object_id"]]:
            emit("ALTER TABLE dbo." + ident(table["name"]) + " WITH " + ("NOCHECK" if constraint["is_not_trusted"] else "CHECK")
                 + " ADD CONSTRAINT " + ident(constraint["name"]) + " CHECK " + constraint["definition"] + ";")
            if constraint["is_disabled"]:
                emit("ALTER TABLE dbo." + ident(table["name"]) + " NOCHECK CONSTRAINT " + ident(constraint["name"]) + ";")

    parts.append("-- ========== 07. DU LIEU SNAPSHOT ==========")
    counts = {}
    for table in tables:
        cols = table_columns[table["name"]]
        projection = ",".join(("CONVERT(varchar(max)," + ident(c["name"]) + ",1) AS " + ident(c["name"]))
                              if c["kind"] in ("binary", "varbinary", "image", "timestamp") else ident(c["name"]) for c in cols)
        rows = query(database, "SELECT " + projection + " FROM dbo." + ident(table["name"]))
        counts[table["name"]] = len(rows)
        if any(c["is_identity"] for c in cols) and rows:
            emit("SET IDENTITY_INSERT dbo." + ident(table["name"]) + " ON;")
        for row in rows:
            emit("INSERT dbo." + ident(table["name"]) + " (" + ",".join(ident(c["name"]) for c in cols)
                 + ") VALUES (" + ",".join(literal(row[c["name"]], c["kind"]) for c in cols) + ");")
        if any(c["is_identity"] for c in cols) and rows:
            emit("SET IDENTITY_INSERT dbo." + ident(table["name"]) + " OFF;")

    parts.append("-- ========== 08. FOREIGN KEY VA TRIGGER ==========")
    foreign_keys = query(database, """SELECT fk.object_id,fk.name,OBJECT_NAME(fk.parent_object_id) AS parent_name,
        OBJECT_NAME(fk.referenced_object_id) AS referenced_name,pc.name AS parent_column,rc.name AS referenced_column,
        fk.delete_referential_action_desc AS on_delete,fk.update_referential_action_desc AS on_update,
        fk.is_disabled,fk.is_not_trusted,fkc.constraint_column_id
        FROM sys.foreign_keys fk JOIN sys.foreign_key_columns fkc ON fkc.constraint_object_id=fk.object_id
        JOIN sys.columns pc ON pc.object_id=fkc.parent_object_id AND pc.column_id=fkc.parent_column_id
        JOIN sys.columns rc ON rc.object_id=fkc.referenced_object_id AND rc.column_id=fkc.referenced_column_id
        ORDER BY fk.object_id,fkc.constraint_column_id""")
    for oid in dict.fromkeys(f["object_id"] for f in foreign_keys):
        group = [f for f in foreign_keys if f["object_id"] == oid]
        fk = group[0]
        emit("ALTER TABLE dbo." + ident(fk["parent_name"]) + " WITH " + ("NOCHECK" if fk["is_not_trusted"] else "CHECK")
             + " ADD CONSTRAINT " + ident(fk["name"]) + " FOREIGN KEY (" + ",".join(ident(f["parent_column"]) for f in group)
             + ") REFERENCES dbo." + ident(fk["referenced_name"]) + " (" + ",".join(ident(f["referenced_column"]) for f in group) + ")"
             + (" ON DELETE " + fk["on_delete"].replace("_", " ") if fk["on_delete"] != "NO_ACTION" else "")
             + (" ON UPDATE " + fk["on_update"].replace("_", " ") if fk["on_update"] != "NO_ACTION" else "") + ";")
        if fk["is_disabled"]:
            emit("ALTER TABLE dbo." + ident(fk["parent_name"]) + " NOCHECK CONSTRAINT " + ident(fk["name"]) + ";")
    modules = query(database, """SELECT o.type,m.definition,m.uses_ansi_nulls,m.uses_quoted_identifier
        FROM sys.sql_modules m JOIN sys.objects o ON o.object_id=m.object_id
        WHERE o.type IN ('P','FN','IF','TF','TR') ORDER BY o.type,o.name""")

    def module_scripts(kinds):
        for module in modules:
            if module["type"].strip() not in kinds:
                continue
            emit("SET ANSI_NULLS " + ("ON" if module["uses_ansi_nulls"] else "OFF") + ";")
            emit("SET QUOTED_IDENTIFIER " + ("ON" if module["uses_quoted_identifier"] else "OFF") + ";")
            emit(module["definition"])

    module_scripts({"TR"})
    parts.append("-- ========== 09. FUNCTION ==========")
    module_scripts({"FN", "IF", "TF"})
    parts.append(views)
    parts.append("-- ========== 11. STORED PROCEDURE DANG CHAY ==========")
    module_scripts({"P"})
    parts.append(signatures)
    for proc in teacher_procs:
        emit("GRANT EXECUTE ON OBJECT::[dbo]." + ident(proc["name"]) + " TO [GiaoVien];")
    for grant in ("GRANT EXECUTE ON dbo.SP_DongBoThoiGianThi TO [sv];", "GRANT EXECUTE ON dbo.SP_TamDungBaiThi TO [sv];"):
        if grant not in signatures:
            emit(grant)
    parts.append("-- ========== 14. DOI SOAT SNAPSHOT ==========")
    for name, count in counts.items():
        emit("IF (SELECT COUNT_BIG(*) FROM dbo." + ident(name) + ") <> " + str(count)
             + " THROW 51203, N'Sai số dòng snapshot', 1;")
    emit("PRINT N'Hoàn tất tạo database.';")
    snapshot = "\n\n".join(parts).replace("\r\n", "\n") + "\n"
    output.write_text(snapshot, encoding="utf-8", newline="\n")
    print(f"Exported {len(tables)} tables, {len(modules)} SQL modules; row counts: {counts}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--database", default="THITRACNGHIEM")
    parser.add_argument("--output", type=Path, default=Path("sql/THITRACNGHIEM-full.sql"))
    args = parser.parse_args()
    export(args.database, args.output)
