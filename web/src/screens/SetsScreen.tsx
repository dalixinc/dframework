// Sets and Numbers in DFramework Web: mathematics, lesson 1.

import { SETS_LESSON } from '../cartridges/sets/all';
import { LessonScreen } from './LessonScreen';
import type { ScreenProps } from './screen';

export const SetsScreen = (props: ScreenProps) => <LessonScreen {...props} lesson={SETS_LESSON} />;
