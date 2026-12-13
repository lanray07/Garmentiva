"""Serialize QA APK rebuilds/installs and private restore rehearsals on this checkout."""
from contextlib import contextmanager
import os
from pathlib import Path
import time

@contextmanager
def qa_lock(timeout=600):
    root=Path(__file__).resolve().parents[1]
    folder=root/'app/build';folder.mkdir(parents=True,exist_ok=True)
    with (folder/'preservation-qa.lock').open('a+b') as stream:
        if stream.seek(0,2)==0:stream.write(b'0');stream.flush()
        deadline=time.monotonic()+timeout
        while True:
            try:
                stream.seek(0)
                if os.name=='nt':
                    import msvcrt
                    msvcrt.locking(stream.fileno(),msvcrt.LK_NBLCK,1)
                else:
                    import fcntl
                    fcntl.flock(stream.fileno(),fcntl.LOCK_EX|fcntl.LOCK_NB)
                break
            except OSError:
                if time.monotonic()>=deadline:raise TimeoutError('Another backup QA operation is still active')
                time.sleep(.2)
        try:yield
        finally:
            stream.seek(0)
            if os.name=='nt':msvcrt.locking(stream.fileno(),msvcrt.LK_UNLCK,1)
            else:fcntl.flock(stream.fileno(),fcntl.LOCK_UN)
