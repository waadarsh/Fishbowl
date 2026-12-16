/* Starts a .NET app from a folder that has no dotnet program of its own.
 * The stock host looks for the runtime next to itself, which is wrong once the program has to live
 * in the APK's native library folder, so the runtime folder is passed in instead.
 * Usage: launcher <dotnet root> <libhostfxr.so> <app.dll> [app arguments] */
#include <dlfcn.h>
#include <stdio.h>

typedef int (*main_startupinfo_fn)(int, const char **, const char *, const char *, const char *);

int main(int argc, const char **argv) {
    if (argc < 4) {
        fprintf(stderr, "usage: %s root hostfxr app.dll [args]\n", argv[0]);
        return 2;
    }
    const char *root = argv[1], *hostfxr = argv[2], *app = argv[3], *self = argv[0];
    void *lib = dlopen(hostfxr, RTLD_NOW);
    if (!lib) {
        fprintf(stderr, "launcher: %s\n", dlerror());
        return 3;
    }
    main_startupinfo_fn run = (main_startupinfo_fn) dlsym(lib, "hostfxr_main_startupinfo");
    if (!run) {
        fprintf(stderr, "launcher: hostfxr_main_startupinfo not found\n");
        return 4;
    }
    argv[3] = self; /* the app sees: launcher, its own arguments */
    return run(argc - 3, argv + 3, self, root, app);
}
