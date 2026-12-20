def fib(n):
    # racuna n-ti Fibonacijev broj
    if n < 2:
        return n

    a, b = 0, 1
    for _ in range(n - 1):
        a, b = b, a + b
    return b


class Counter:
    def __init__(self, start=0):
        self.value = start

    def bump(self):
        self.value += 1
        return self.value


total = sum([
    fib(i)
    for i in range(10)
])
print("fib sum:", total, 2 ** 10, 7 // 2)
