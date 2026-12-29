"""Patch apkeep 1.1.0 so APKPure downloads pick one exact build.

apkeep takes the first file listed for a version, whatever its CPU type. This
makes it list every Instagram build it sees and take the one whose download
name starts with $IG_URL_PREFIX.
"""
import sys

path = sys.argv[1]
src = open(path).read()
old_re = 'let regex_string = format!("[[:^digit:]]{}:(?s:.)+?{}", regex::escape(&app_version), crate::consts::APKPURE_DOWNLOAD_URL_REGEX);'
new_re = ('let regex_string = format!(r"(X?APKJ)..(https?://[a-zA-Z0-9.-]+/b/X?APK/{}[-a-zA-Z0-9_%.~?&=]*)", '
          'std::env::var("IG_URL_PREFIX").unwrap()); let _ = &app_version;')
old_body = "let body = response.text().await.unwrap();\n            match re.captures(&body)"
new_body = ('let body = response.text().await.unwrap();\n'
            '            for c in Regex::new(r"/b/X?APK/([A-Za-z0-9_-]{40,80})").unwrap().captures_iter(&body) { println!("OFFERED {}", &c[1]); }\n'
            '            match re.captures(&body)')
assert src.count(old_re) == 1 and src.count(old_body) == 1, "apkeep source changed"
open(path, "w").write(src.replace(old_re, new_re).replace(old_body, new_body))
