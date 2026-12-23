#!/usr/bin/env python3
"""Builds both forms: phase 1 (golden) and phase 2 (white). Run from the repo root:  python tools/generate_all.py"""
import os, subprocess, sys
here = os.path.join(os.path.dirname(os.path.abspath(__file__)), "generate_assets.py")
subprocess.check_call([sys.executable, os.path.join(os.path.dirname(here), "generate_fx.py")])
for variant in ("p1", "p2"):
    subprocess.check_call([sys.executable, here], env={**os.environ, "GB_VARIANT": variant})
