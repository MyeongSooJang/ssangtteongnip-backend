"""국민연금 가입 사업장 CSV를 company_directory 적재 SQL로 바꾼다.

원본: https://www.data.go.kr/data/15083277/fileData.do (월간, CP949)

    python scripts/build_company_directory.py <원본.csv> <결과.sql>
    psql -v ON_ERROR_STOP=1 -d <DB> -f <결과.sql>

company_directory 테이블은 앱을 한 번 기동해 만든 뒤에 적재한다.
"""
import csv
import re
import sys
import unicodedata

IT_INDUSTRY_CODES = {
    "642004",  # 포털 및 기타 인터넷 정보 매개 서비스업
    "721000",  # 컴퓨터 시스템 통합 자문 및 구축 서비스업
    "722000", "722001", "722002", "722003", "722004", "722005",  # 소프트웨어 개발, 프로그래밍
    "723000", "723001",  # 자료 처리, 호스팅
    "724000", "724002",  # 데이터베이스·정보 제공
    "729000",  # 기타 정보 기술 서비스업
}
UNKNOWN_INDUSTRY_CODES = {"999999", "000000"}
REGISTERED = "1"
# 건설 현장별 일용직 등록 표기다. 회사가 아니다. '윤일용내과'처럼 이름에 글자만 들어간 곳은 남긴다.
DAILY_WORKER_MARK = re.compile(r"건설\s*일용|일용\s*(직|근로|현장|관리)|[<\[/(（_-]\s*일용|일용\s*[>\]/)）]")
EXPECTED_COLUMNS = {1: "사업장명", 2: "사업자등록번호", 3: "사업장가입상태코드",
                    13: "사업장업종코드", 14: "사업장업종코드명", 18: "가입자수"}

# CompanyCatalogEntry.normalizeSearchText와 같은 규칙이어야 한다.
CORPORATE_FORM = re.compile(r"\(주\)|㈜|주식회사")
NON_SEARCHABLE = re.compile(r"[^0-9a-z가-힣]")
DISPLAY_CORPORATE_FORM = re.compile(r"[(（]\s*주\s*[)）]|㈜|주식회사")


def normalize_search_text(text):
    compatible = unicodedata.normalize("NFKC", text).lower()
    return NON_SEARCHABLE.sub("", CORPORATE_FORM.sub("", compatible))


def build_directory(rows):
    """rows는 원본 CSV의 헤더를 뺀 줄이다. (name, search_name, industry, employee_count, it_related) 목록을 반환한다."""
    workplaces = {}
    for row in rows:
        name, business_number, status = row[1], row[2], row[3]
        code, industry, employees = row[13], row[14], int(row[18] or 0)
        search_name = normalize_search_text(name)
        if status != REGISTERED or DAILY_WORKER_MARK.search(name) or not search_name:
            continue
        workplace = workplaces.setdefault((search_name, business_number), {
            "name": DISPLAY_CORPORATE_FORM.sub("", name).strip(),
            "industry": None, "industry_size": -1, "employees": 0, "it": False,
        })
        workplace["employees"] += employees
        workplace["it"] = workplace["it"] or code in IT_INDUSTRY_CODES
        # 업종을 알 수 있는 행 중 직원이 가장 많은 행의 업종을 쓴다.
        if code not in UNKNOWN_INDUSTRY_CODES and employees > workplace["industry_size"]:
            workplace["industry"] = " ".join(industry.split())
            workplace["industry_size"] = employees

    # 이름이 같은 회사가 여럿이면 하나만 남긴다. IT 회사를 먼저, 그다음 직원이 많은 곳을 고른다.
    chosen = {}
    for (search_name, _), workplace in workplaces.items():
        current = chosen.get(search_name)
        if current is None or (workplace["it"], workplace["employees"]) > (current["it"], current["employees"]):
            chosen[search_name] = workplace
    return [(w["name"], search_name, w["industry"], w["employees"], w["it"])
            for search_name, w in chosen.items()]


def copy_field(value):
    """PostgreSQL COPY 텍스트 형식의 한 칸으로 바꾼다."""
    if value is None:
        return r"\N"
    if isinstance(value, bool):
        return "t" if value else "f"
    return str(value).replace("\\", "\\\\").replace("\t", " ").replace("\r", " ").replace("\n", " ")


def write_sql(companies, out):
    # 한국어 Windows의 psql은 기본 인코딩이 UTF-8이 아니다.
    out.write("SET client_encoding = 'UTF8';\n")
    out.write("BEGIN;\n")
    out.write("TRUNCATE company_directory RESTART IDENTITY;\n")
    out.write("COPY company_directory (name, search_name, industry, employee_count, it_related) FROM stdin;\n")
    for company in companies:
        out.write("\t".join(copy_field(value) for value in company) + "\n")
    out.write("\\.\n")
    out.write("COMMIT;\n")
    # 부분 일치 검색(LIKE '%검색어%')용 인덱스다.
    out.write("CREATE EXTENSION IF NOT EXISTS pg_trgm;\n")
    out.write("CREATE INDEX IF NOT EXISTS idx_company_directory_search_name "
              "ON company_directory USING gin (search_name gin_trgm_ops);\n")
    out.write("ANALYZE company_directory;\n")


def check_header(header):
    """원본의 컬럼 구성이 바뀌면 엉뚱한 값을 적재하지 않고 멈춘다."""
    for index, column in EXPECTED_COLUMNS.items():
        if len(header) <= index or not header[index].startswith(column):
            sys.exit(f"{index + 1}번째 컬럼이 {column}이 아니다. 원본 파일을 확인한다.")


def main(source, target):
    # 인코딩이 다르면 깨진 이름을 적재하지 않고 여기서 실패한다.
    with open(source, encoding="cp949", newline="") as file:
        rows = csv.reader(file)
        check_header(next(rows))
        companies = build_directory(rows)
    # 원본이 잘못됐을 때 적재 SQL이 기존 목록을 비우지 않게 한다.
    if not companies:
        sys.exit("회사가 한 곳도 없어 SQL을 만들지 않는다. 원본 파일을 확인한다.")
    with open(target, "w", encoding="utf-8", newline="\n") as out:
        write_sql(companies, out)
    print(f"{len(companies)}곳, IT {sum(1 for c in companies if c[4])}곳 -> {target}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
