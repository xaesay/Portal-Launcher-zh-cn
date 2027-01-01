# 拼音词库生成工具 / Pinyin dictionary tools

`res/raw/pinyin.dat` 由本目录的 `gen_dict.py` 使用三个公开数据源生成：

- [mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data) — MIT，© 2016 mozillazg（单字读音）
- [fxsjy/jieba](https://github.com/fxsjy/jieba) `dict.txt` — MIT，© 2013 Sun Junyi（字词频率）
- [CC-CEDICT](https://cc-cedict.org/) — CC BY-SA 4.0，© MDBG 与 CC-CEDICT 贡献者（词语拼音）

完整许可文本与修改说明见仓库根目录的 [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)。

## 重新生成

需要 Python 3（只用标准库）：

```bash
cd tools
./dl_data.sh          # 下载原始数据到 tools/data/（不提交到仓库）
python3 gen_dict.py   # 重新生成 ../res/raw/pinyin.dat
```

`gen_dict.py` 可接受两个可选参数：词频下限（默认 20）与最大词长（默认 6），例如 `python3 gen_dict.py 20 6`。
