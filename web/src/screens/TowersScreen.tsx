// Adding to Towers in DFramework Web: mathematics, lesson 2.

import { TOWERS_LESSON } from '../cartridges/towers/all';
import { LessonScreen } from './LessonScreen';
import type { ScreenProps } from './screen';

export const TowersScreen = (props: ScreenProps) => <LessonScreen {...props} lesson={TOWERS_LESSON} />;
