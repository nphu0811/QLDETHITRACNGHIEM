"""Check current NetBeans .form/source contracts without writing files."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

base = Path(__file__).resolve().parents[1] / 'src/main/java'
count = 0
for form in base.rglob('*.form'):
    root = ET.parse(form).getroot()
    source = form.with_suffix('.java').read_text(encoding='utf-8-sig')
    components = [n for n in root.iter() if n.tag in ('Component', 'Container') and n.get('name')]
    names = [n.get('name') for n in components]
    assert len(names) == len(set(names)), (form, 'duplicate component names')
    for node in components:
        name = node.get('name')
        assert re.search(r'private\s+(?:final\s+)?' + re.escape(node.get('class')) + r'(?:<[^>]+>)?\s+' + re.escape(name) + r'\s*;', source), (form, name)
        for prop in node.findall('./Properties/Property[@name="text"]'):
            assert prop.get('value') in source, (form, name, 'label mismatch')
        table = node.find('./Properties/Property[@name="model"]/Table')
        if table is not None:
            assert table.get('rowCount') == '0', (form, name, 'unexpected design rows')
            start = source.index(name + '.setModel(')
            model = re.search(r'new String\s*\[\]\s*\{(.*?)\}', source[start:], re.S)
            assert model is not None, (form, name, 'missing column model')
            titles = re.findall(r'"((?:[^"\\]|\\.)*)"', model.group(1))
            expected = [c.get('title') for c in table.findall('Column')]
            assert titles == expected, (form, name, titles, expected)
    for event in root.findall('.//EventHandler'):
        signature = 'void ' + event.get('handler') + '(' + event.get('parameters') + ' evt)'
        assert signature in source, (form, signature)
    for layout in root.findall('.//Layout'):
        if layout.get('class'): continue
        axes = []
        for axis in ('0', '1'):
            group = layout.find(f'DimensionLayout[@dim="{axis}"]/Group')
            assert group is not None, (form, axis)
            ids = [n.get('id') for n in group.iter('Component')]
            assert len(ids) == len(set(ids)), (form, 'duplicate layout references')
            axes.append(set(ids))
        assert axes[0] == axes[1], (form, 'layout axes mismatch')
    count += 1
assert count == 18, count
print(f'PASS: {count} NetBeans form/source pairs, event signatures, table columns, labels and layout axes.')
