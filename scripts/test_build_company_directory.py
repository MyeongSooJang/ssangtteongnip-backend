import unittest

from build_company_directory import build_directory, check_header, copy_field, normalize_search_text


def row(name, business_number="120814", code="722000", industry="응용 소프트웨어 개발 및 공급업",
        employees=10, status="1"):
    values = [""] * 22
    values[1], values[2], values[3] = name, business_number, status
    values[13], values[14], values[18] = code, industry, str(employees)
    return values


class BuildDirectoryTest(unittest.TestCase):

    def test_이름에서_법인_형태를_뗀다(self):
        companies = build_directory([row("（주）비바리퍼블리카")])

        self.assertEqual([("비바리퍼블리카", "비바리퍼블리카", "응용 소프트웨어 개발 및 공급업", 10, True)], companies)

    def test_이름과_사업자번호가_같은_사업장은_직원_수를_합친다(self):
        companies = build_directory([row("삼성물산(주)", employees=3040), row("삼성물산(주)", employees=4716)])

        self.assertEqual([7756], [c[3] for c in companies])

    def test_이름만_같은_다른_회사는_직원이_많은_곳만_남긴다(self):
        companies = build_directory([
            row("주식회사 한빛", business_number="111111", employees=5),
            row("(주)한빛", business_number="222222", employees=50)])

        self.assertEqual([("한빛", 50)], [(c[0], c[3]) for c in companies])

    def test_이름이_같으면_직원이_적어도_IT_회사를_남긴다(self):
        companies = build_directory([
            row("한빛", business_number="111111", code="515030", industry="도매업", employees=500),
            row("한빛", business_number="222222", employees=5)])

        self.assertEqual([(5, True)], [(c[3], c[4]) for c in companies])

    def test_전각과_반각_괄호가_섞인_법인_표기도_뗀다(self):
        companies = build_directory([row("경동건설(주）")])

        self.assertEqual(["경동건설"], [c[0] for c in companies])

    def test_업종을_알_수_없으면_업종을_비운다(self):
        companies = build_directory([row("우아한형제들", code="999999", industry="BIZ_NO미존재사업장")])

        self.assertEqual([(None, False)], [(c[2], c[4]) for c in companies])

    def test_업종을_알_수_있는_사업장이_있으면_그_업종을_쓴다(self):
        companies = build_directory([
            row("카카오", code="999999", industry="BIZ_NO미존재사업장", employees=100),
            row("카카오", employees=1)])

        self.assertEqual(["응용 소프트웨어 개발 및 공급업"], [c[2] for c in companies])

    def test_탈퇴_사업장과_일용직_등록은_뺀다(self):
        companies = build_directory([
            row("폐업", status="2"), row("창원기전/일용/공사"),
            row("대련건설<건설일용>도로 공사"), row("삼아에코빌-<일용>설비공사"), row("경서/건설일용관리")])

        self.assertEqual([], companies)

    def test_이름에_일용이라는_글자만_있는_회사는_남긴다(self):
        companies = build_directory([row("윤일용내과의원"), row("비오리테일용현지점")])

        self.assertEqual(2, len(companies))

    def test_원본의_컬럼_구성이_다르면_멈춘다(self):
        with self.assertRaises(SystemExit):
            check_header(["자료생성년월", "다른컬럼"])

    def test_검색용_이름은_법인_형태와_공백과_기호를_지운다(self):
        self.assertEqual("abc코리아", normalize_search_text("㈜ ＡＢＣ 코리아."))

    def test_빈_업종은_COPY의_NULL로_쓴다(self):
        self.assertEqual(r"\N", copy_field(None))


if __name__ == "__main__":
    unittest.main()
