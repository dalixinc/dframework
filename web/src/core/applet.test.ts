import { describe, expect, it } from 'vitest';
import { diskDoctorText } from '../testFiles';
import { readApplet, relaxedJson } from './applet';
import { appletBar } from './appletBar';

describe('relaxedJson', () => {
  it('drops comments and a comma after the last item', () => {
    expect(JSON.parse(relaxedJson('{"a": [1, 2,], // two\n "b": 3,}'))).toEqual({ a: [1, 2], b: 3 });
  });

  it('leaves quoted text alone', () => {
    expect(JSON.parse(relaxedJson('{"url": "http://x", "q": "say \\"//\\"", "c": ",]"}')))
      .toEqual({ url: 'http://x', q: 'say "//"', c: ',]' });
  });
});

describe('readApplet', () => {
  it('reads Disk Doctor as it is', () => {
    const applet = readApplet(diskDoctorText);
    expect(applet.name).toBe('Disk Doctor');
    expect(applet.iconSet).toBe('jewels');
    expect(applet.breadcrumbs).toBe(true);
    expect(applet.bar.map((group) => group.title)).toEqual(['Examine', 'Tools']);
    const [disks, logs] = applet.bar[0].items;
    expect(disks).toEqual({
      plugin: 'com.dframework.os', title: 'Disks', colour: 'amber', with: 'disks',
      values: { allow: ['Disks'], 'limit.seconds': 300, 'safety.level': 'look' }, fixed: ['safety.level'],
    });
    expect(logs.values).toEqual({ allow: ['Logs'], 'limit.lines': 5000, 'safety.level': 'look' });
    expect(applet.bar[1].items[0]).toMatchObject({ plugin: 'com.dframework.apps', title: '', colour: 'default', values: {} });
  });

  it('says plainly what is wrong', () => {
    expect(() => readApplet('not json')).toThrow("This isn't an applet file");
    expect(() => readApplet('{"format": 2, "name": "x", "bar": []}')).toThrow('format 1 only');
    expect(() => readApplet('{"format": 1, "bar": []}')).toThrow('needs "name"');
    expect(() => readApplet('{"format": 1, "name": "x"}')).toThrow('needs "bar"');
    expect(() => readApplet('{"format": 1, "name": "x", "bar": [{"group": "G", "items": [{"plugin": "p", "colour": "pink"}]}]}'))
      .toThrow('"pink" isn\'t a colour');
  });
});

describe('appletBar', () => {
  it("builds Disk Doctor's bar with its names and colours", () => {
    expect(appletBar(readApplet(diskDoctorText))).toEqual([
      {
        title: 'Examine',
        items: [
          { id: 'com.dframework.os#disks', title: 'Disks', iconId: 'os-commander', colour: 'amber' },
          { id: 'com.dframework.os#logs', title: 'Logs', iconId: 'os-commander', colour: 'emerald' },
        ],
      },
      { title: 'Tools', items: [{ id: 'com.dframework.apps', title: 'App Manager', iconId: 'app-manager', colour: 'default' }] },
    ]);
  });

  it('shows a plugin it does not know with a warning', () => {
    const applet = readApplet('{"format": 1, "name": "x", "bar": [{"group": "G", "items": [{"plugin": "com.example.gone", "colour": "ruby"}]}]}');
    expect(appletBar(applet)[0].items[0]).toEqual({ id: 'com.example.gone', title: 'com.example.gone', iconId: 'warning', colour: 'default' });
  });
});
