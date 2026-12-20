x = 1_000 + 0xFF + 0o17 + 0b1010
y = 3.14 + .5 + 1e-3 + 2j
s1 = 'jednostruki'
s2 = "dvostruki \"escape\""
s3 = r"sirov\string"
s4 = f"vrednost: {x + 1}"
s5 = b"bajtovi"
doc = """Viseredni
string sa "navodnicima"
unutar"""
total = x + \
    y
if x > 1 and y is not None:
    print(s1, s2, s3)
