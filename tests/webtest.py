"""Render the packaged kit in a real Chromium WebGL2 context before installing Android."""
from playwright.sync_api import sync_playwright
from pathlib import Path
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from threading import Thread
from functools import partial
import sys

assets=Path(sys.argv[1]).resolve()
server=ThreadingHTTPServer(("127.0.0.1",0),partial(SimpleHTTPRequestHandler,directory=assets))
Thread(target=server.serve_forever,daemon=True).start()
with sync_playwright() as p:
    chrome=p.chromium.launch(executable_path=sys.argv[2],args=["--enable-unsafe-swiftshader","--use-angle=swiftshader","--no-sandbox"])
    for kind,height,items in [('button',56,['Next']),('dock',106,['Home','Explore','Radio','Library','Search']),('hero',322,['Encore your year in music.','Highlight Reel']),('tabs',38,['Albums','Songs','Artists']),('range',58,['Volume']),('switch',52,['Motion'])]:
        page=chrome.new_page(viewport={'width':354 if kind=='dock' else 322,'height':height},device_scale_factor=2,has_touch=True,is_mobile=True)
        logs=[]
        page.on("console",lambda msg:logs.append(msg.text[:280]))
        page.on("pageerror",lambda msg:logs.append(str(msg)[:280]))
        page.goto('http://127.0.0.1:%s/index.html'%server.server_port)
        args=dict(kind=kind,items=items,dark=True,value=int(kind=="button"),min=0,max=100,step=1,rtl=False)
        page.evaluate("p=>window.mountPodium(p)",args)
        page.wait_for_timeout(1100)
        print(kind,logs,flush=True)
        page.screenshot(path='/tmp/'+kind+'-kit.png')
        assert 'PodiumGlass/ready' in logs and 'PodiumGlass/unavailable' not in logs
        if kind=='dock':
            page.get_by_role("tab",name="Library").tap()
            page.evaluate("p=>window.mountPodium(p)",dict(args,value=3))
            page.wait_for_timeout(130)
            page.screenshot(path='/tmp/dock-travel.png')
            assert 'PodiumGlass/choose/3' in logs
        if kind in ('hero','button'):
            with page.expect_console_message(predicate=lambda m:m.text=='PodiumGlass/choose/0',timeout=3500):
                page.locator('button').tap()
            assert 'PodiumGlass/choose/0' in logs
        if kind=='tabs':page.get_by_role('radio').last.tap()
        if kind=='range':page.mouse.click(170,29)
        if kind=='switch':page.get_by_role('switch').tap()
        page.wait_for_timeout(430)
        print(kind,logs[-3:],flush=True)
        assert sum(l.startswith('PodiumGlass/choose/') for l in logs)==1, logs
        assert 'PodiumGlass/unavailable' not in logs
        page.close()
    chrome.close()
server.shutdown()
