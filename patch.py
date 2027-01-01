import glob, re, sys
# Engine button: stop it replaying the welcome animation
f = glob.glob('work/smali*/com/cardash/launcher/HomeActivity$$ExternalSyntheticLambda34.smali')
assert len(f) == 1, 'engine handler not found'
s, n = re.subn(r'\n +invoke-static \{v0, p1\}, Lcom/cardash/launcher/HomeActivity;->\$r8\$lambda\$\w+\([^\n]*', '', open(f[0]).read())
assert n == 1, 'patch did not apply'
open(f[0], 'w').write(s)
print('patched engine button')

# Hook the added screens in at the end of setUpDashboard
h = glob.glob('work/smali*/com/cardash/launcher/HomeActivity.smali')[0]
s = open(h).read()
a = s.index('.method private final setUpDashboard()V')
b = s.index('.end method', a)
body = s[a:b]
assert 'return-void' in body
body = body.replace('return-void', 'invoke-static/range {p0 .. p0}, Lcom/cardash/launcher/Extras;->attach(Landroid/app/Activity;)V\n\n    return-void')
open(h, 'w').write(s[:a] + body + s[b:])
print('hooked extras')
