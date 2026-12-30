/* A struct in memory, and the same fields written by hand (Listing ch10-padding). */
#include <stdint.h>
#include <stdio.h>
#include <string.h>

struct order {               /* 1 + 4 + 2 = 7 bytes? */
    uint8_t  version;
    uint32_t id;
    uint16_t quantity;
};

static void dump(const char *name, const void *data, size_t n) {
    const unsigned char *p = data;
    printf("%-12s %2zu bytes ", name, n);
    for (size_t i = 0; i < n; i++) printf(" %02x", p[i]);
    printf("\n");
}

int main(void) {
    struct order o;
    memset(&o, 0xee, sizeof o);              /* makes the gaps visible */
    o.version = 1; o.id = 1001; o.quantity = 2;
    dump("struct", &o, sizeof o);

    unsigned char w[7] = { o.version,
        o.id >> 24, o.id >> 16, o.id >> 8, o.id,
        o.quantity >> 8, o.quantity };
    dump("by hand", w, sizeof w);
    printf("long has %zu bytes, char is %s\n", sizeof(long),
           (char) 0xff < 0 ? "signed" : "unsigned");
}
