// The ideas that more than one part of the Learning System uses, for "Same idea elsewhere", as on the desktop (SharedIdeas in
// dframework-learning-core). Both read the same list.

export interface Place {
  lesson: string;
  lessonName: string;
  part: number;
  partName: string;
}

export interface Idea {
  name: string;
  places: Place[];
}

export const placeLabel = (place: Place) => `${place.lessonName}: part ${place.part}, ${place.partName}`;

export function readIdeas(text: string): Idea[] {
  const lessons = new Map<string, string>();
  const ideas: Idea[] = [];
  for (const line of text.split(/\r?\n/)) {
    if (!line.trim() || line.startsWith('#')) {
      continue;
    }
    const colon = line.indexOf(': ');
    const [what, lesson, part] = line.slice(0, colon).split(' ');
    const value = line.slice(colon + 2).trim();
    if (what === 'lesson') {
      lessons.set(lesson, value);
    } else if (what === 'idea') {
      ideas.push({ name: value, places: [] });
    } else if (what === 'in' && lessons.has(lesson)) {
      ideas[ideas.length - 1].places.push({ lesson, lessonName: lessons.get(lesson)!, part: Number(part), partName: value });
    } else {
      throw new Error(line);
    }
  }
  return ideas;
}

export const IDEAS = readIdeas(__LEARNING_IDEAS__);

/** The ideas in this lesson that another shares, leaving out every lesson that isn't there to go to. */
export function ideasFrom(lesson: string, there: (lesson: string) => boolean, ideas = IDEAS): Idea[] {
  return ideas.map((idea) => ({ ...idea, places: idea.places.filter((place) => place.lesson === lesson || there(place.lesson)) }))
    .filter(({ places }) => places.some((place) => place.lesson === lesson) && places.some((place) => place.lesson !== lesson));
}
