"""Codehub's Python runner. Called from Kotlin (PyRunner)."""
import builtins
import ctypes
import io
import os
import runpy
import sys
import threading
import traceback


class _Out(io.TextIOBase):
    def __init__(self, fn):
        self._fn = fn

    def writable(self):
        return True

    def write(self, s):
        if s:
            self._fn(s)
        return len(s)

    def flush(self):
        pass

    def isatty(self):
        return False


class _In(io.TextIOBase):
    def __init__(self, rl):
        self._rl = rl

    def readable(self):
        return True

    def readline(self, size=-1):
        line = self._rl("")
        return "" if line is None else line + "\n"

    def read(self, size=-1):
        parts = []
        while True:
            line = self.readline()
            if not line:
                break
            parts.append(line)
        return "".join(parts)

    def isatty(self):
        return False


def _fmt(etype, value, tb):
    skip = ("runpy.py", "kith_runner.py")
    frames = [f for f in traceback.extract_tb(tb) if not f.filename.endswith(skip)]
    out = ""
    if frames:
        out += "Traceback (most recent call last):\n" + "".join(traceback.format_list(frames))
    out += "".join(traceback.format_exception_only(etype, value))
    return out


def run(path, bridge):
    bridge.started(threading.get_ident())
    saved = (sys.stdout, sys.stderr, sys.stdin, builtins.input, sys.argv, os.getcwd(), list(sys.path))
    sys.stdout = _Out(bridge.emit)
    sys.stderr = _Out(bridge.emitErr)
    sys.stdin = _In(bridge.readLine)

    def _input(prompt=""):
        if prompt:
            sys.stdout.write(str(prompt))
        line = bridge.readLine(str(prompt))
        if line is None:
            raise EOFError("EOF when reading a line")
        return line

    builtins.input = _input
    folder = os.path.dirname(path) or "."
    try:
        os.chdir(folder)
    except OSError:
        pass
    sys.path.insert(0, folder)
    sys.argv = [path]
    try:
        runpy.run_path(path, run_name="__main__")
    except SystemExit as e:
        if e.code not in (None, 0):
            bridge.emitErr("Exited with code %s\n" % (e.code,))
    except KeyboardInterrupt:
        bridge.emitErr("\nStopped (KeyboardInterrupt)\n")
    except BaseException:
        et, ev, tb = sys.exc_info()
        bridge.emitErr(_fmt(et, ev, tb))
    finally:
        sys.stdout, sys.stderr, sys.stdin, builtins.input, sys.argv = saved[:5]
        try:
            os.chdir(saved[5])
        except OSError:
            pass
        sys.path[:] = saved[6]


def stop(tid):
    ctypes.pythonapi.PyThreadState_SetAsyncExc(ctypes.c_ulong(tid), ctypes.py_object(KeyboardInterrupt))
