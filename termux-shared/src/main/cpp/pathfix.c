/* The bundled programs were built for Termux and still open files under Termux's folder, which this
 * app cannot reach. Loaded with LD_PRELOAD, this sends those opens to the same file under
 * $POCKETFIN_PREFIX. Without it .NET fails on resolv.conf and Jellyfin sees no network interfaces. */
#define _GNU_SOURCE
#include <dlfcn.h>
#include <fcntl.h>
#include <limits.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define TERMUX "/data/data/com.termux/files/usr/"

static const char *redirect(const char *path, char *buffer) {
    const char *prefix;
    if (!path || strncmp(path, TERMUX, sizeof(TERMUX) - 1) != 0) return path;
    prefix = getenv("POCKETFIN_PREFIX");
    if (!prefix) return path;
    if (snprintf(buffer, PATH_MAX, "%s/%s", prefix, path + sizeof(TERMUX) - 1) >= PATH_MAX) return path;
    return buffer;
}

#define WRAP(name)                                                              \
    int name(const char *path, int flags, ...) {                                \
        static int (*next)(const char *, int, ...);                             \
        char buffer[PATH_MAX];                                                  \
        mode_t mode = 0;                                                        \
        if (flags & (O_CREAT | O_TMPFILE)) {                                    \
            va_list args;                                                       \
            va_start(args, flags);                                              \
            mode = (mode_t) va_arg(args, int);                                  \
            va_end(args);                                                       \
        }                                                                       \
        if (!next) next = (int (*)(const char *, int, ...)) dlsym(RTLD_NEXT, #name); \
        return next(redirect(path, buffer), flags, mode);                       \
    }

WRAP(open)
WRAP(open64)
