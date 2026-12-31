// The setup's Python as a program of its own: a native library folder may only hold lib*.so files, so it is packed as libpyrun.so and started by path
#include <Python.h>
int main(int argc, char **argv) { return Py_BytesMain(argc, argv); }
