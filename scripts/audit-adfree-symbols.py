"""List old hook symbols and selected replacement classes in the supplied host APK.

Usage: python audit-adfree-symbols.py HOST.apk OLD_MainHook.java
Requires androguard 4.x.
"""

import re
import sys
import zipfile
from pathlib import Path
from androguard.core.dex import DEX
from loguru import logger
logger.remove()
src = Path(sys.argv[2]).read_text(encoding='utf-8')
classes = set(re.findall(r'"([A-Za-z][\w$]*(?:\.[\w$]+)+)"',src))
pattern = re.compile(r'Story.*(?:Intercept|Activity)|RouteRequest|BLRouter;|MainActivitySplashComponentExtKt|BasicIndexItem|AdDanmaku|PageBuildComponent|PegasusGsonParser|KntrSplash|SplashComponent|BannerV8|MinePage|MenuGroupV2|FollowingCard|LiveRoomOperationContainer|PlantSeedsSection|VideoDetailPanelHelper|VideoRelateAdViewFactory|VDPausedPage|AdComment|OgvActivityHalfScreen|jh82;|StoryEntrance|HomeSideCenterTab|BundleLike')
with zipfile.ZipFile(sys.argv[1]) as apk:
    for member in apk.namelist():
        if not re.fullmatch(r'classes\d*\.dex', member):
            continue
        dex = DEX(apk.read(member))
        for cls in dex.get_classes():
            name = cls.get_name()
            dotted = name[1:-1].replace('/','.')
            if dotted not in classes and not pattern.search(name):
                continue
            print(dotted, '|', cls.get_superclassname(), '|', ' '.join(f'{m.get_name()}{m.get_descriptor()}' for m in cls.get_methods()), flush=True)

